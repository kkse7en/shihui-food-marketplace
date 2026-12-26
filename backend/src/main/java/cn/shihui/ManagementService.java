package cn.shihui;

import java.net.URI;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ManagementService {
  private final Database db;
  private final EventHub hub;

  ManagementService(Database db, EventHub hub) {
    this.db = db;
    this.hub = hub;
  }

  void notifyUser(String userId, String title, String message, String link) {
    db.update(
        "INSERT INTO notifications(id,user_id,title,message,link,created_at) VALUES(?,?,?,?,?,?)",
        db.id(),
        userId,
        title,
        message,
        link,
        db.now());
  }

  @Transactional
  public String category(String id, CategoryInput input) {
    if (id == null) {
      id = "custom-" + db.id();
      db.update(
          "INSERT INTO categories(id,name,description) VALUES(?,?,?)",
          id,
          input.name().trim(),
          input.description().trim());
    } else if (db.update(
            "UPDATE categories SET name=?,description=? WHERE id=?",
            input.name().trim(),
            input.description().trim(),
            id)
        == 0) throw ApiException.missing();
    hub.changed();
    return id;
  }

  @Transactional
  public void deleteCategory(String id) {
    if (db.count("SELECT COUNT(*) FROM offers WHERE category_id=?", id) > 0
        || db.count("SELECT COUNT(*) FROM merchant_applications WHERE category_id=?", id) > 0)
      throw new ApiException(409, "该分类已有商品或商家申请，不能删除");
    if (db.update("DELETE FROM categories WHERE id=?", id) == 0) throw ApiException.missing();
    hub.changed();
  }

  @Transactional
  public void apply(AuthService.Actor user, ApplicationInput input) {
    if (!user.role().equals("MERCHANT")) throw new ApiException(403, "请使用商家账号提交入驻申请");
    db.one("SELECT id FROM users WHERE id=? FOR UPDATE", user.id());
    db.one("SELECT id FROM categories WHERE id=?", input.categoryId());
    List<Map<String, Object>> old =
        db.rows("SELECT * FROM merchant_applications WHERE user_id=? FOR UPDATE", user.id());
    if (!old.isEmpty() && !"revision".equals(old.get(0).get("status")))
      throw new ApiException(409, "当前申请已提交，请等待审核结果");
    if (old.isEmpty())
      db.update(
          "INSERT INTO"
              + " merchant_applications(id,user_id,shop_name,contact_name,phone,category_id,address,status,submitted_at)"
              + " VALUES(?,?,?,?,?,?,?,'pending',?)",
          db.id(),
          user.id(),
          input.shopName().trim(),
          input.contactName().trim(),
          input.phone(),
          input.categoryId(),
          input.address().trim(),
          db.now());
    else
      db.update(
          "UPDATE merchant_applications SET"
              + " shop_name=?,contact_name=?,phone=?,category_id=?,address=?,status='pending',note='',revision=revision+1,submitted_at=?"
              + " WHERE user_id=?",
          input.shopName().trim(),
          input.contactName().trim(),
          input.phone(),
          input.categoryId(),
          input.address().trim(),
          db.now(),
          user.id());
    for (Map<String, Object> admin : db.rows("SELECT id FROM users WHERE role='ADMIN'"))
      notifyUser(Database.str(admin, "id"), "新的商家申请", input.shopName() + " 提交了入驻资料", "/admin");
    hub.changedFor(user.id());
    hub.changedForRole("ADMIN");
  }

  @Transactional
  public void review(AuthService.Actor admin, String id, ReviewInput input) {
    Map<String, Object> application =
        db.one("SELECT * FROM merchant_applications WHERE id=? FOR UPDATE", id);
    if (!"pending".equals(application.get("status"))) throw new ApiException(409, "只有待审核申请可以处理");
    if (Database.number(application, "revision") != input.revision())
      throw new ApiException(409, "商家已重新提交，请核对最新资料后再审核");
    String owner = Database.str(application, "userId");
    db.update(
        "UPDATE merchant_applications SET status=?,note=? WHERE id=?",
        input.status(),
        input.note().trim(),
        id);
    if ("approved".equals(input.status())) {
      db.update(
          "INSERT INTO stores(id,owner_id,name,address) VALUES(?,?,?,?)",
          db.id(),
          owner,
          application.get("shopName"),
          application.get("address"));
      db.update("UPDATE users SET role='MERCHANT' WHERE id=? AND role='CUSTOMER'", owner);
    }
    db.update(
        "INSERT INTO application_reviews(id,application_id,reviewer_id,decision,note,created_at)"
            + " VALUES(?,?,?,?,?,?)",
        db.id(),
        id,
        admin.id(),
        input.status(),
        input.note().trim(),
        db.now());
    notifyUser(
        owner,
        "approved".equals(input.status()) ? "入驻申请已通过" : "入驻资料待补充",
        input.note().trim(),
        "/seller");
    hub.changedFor(owner);
    hub.changedForRole("ADMIN");
  }

  Map<String, Object> store(AuthService.Actor user) {
    if (!user.role().equals("MERCHANT")) throw ApiException.missing();
    return db.one(
        "SELECT s.* FROM stores s JOIN merchant_applications a ON a.user_id=s.owner_id WHERE"
            + " s.owner_id=? AND a.status='approved'",
        user.id());
  }

  @Transactional
  public String saveOffer(AuthService.Actor user, String id, OfferInput input) {
    Map<String, Object> store = store(user);
    Map<String, Object> previous =
        id == null
            ? null
            : db.one(
                "SELECT * FROM offers WHERE id=? AND store_id=? FOR UPDATE", id, store.get("id"));
    if (previous != null
        && (input.version() == null
            || ((Number) previous.get("version")).longValue() != input.version()))
      throw new ApiException(409, "商品余量已变化，请刷新后重新编辑");
    db.one("SELECT id FROM categories WHERE id=?", input.categoryId());
    LocalDate date = LocalDate.parse(input.pickupDate());
    LocalDateTime start = date.atTime(LocalTime.parse(input.pickupStart())),
        end = date.atTime(LocalTime.parse(input.pickupEnd()));
    String status = input.status() == null ? "active" : input.status();
    if (input.price().compareTo(input.originalPrice()) > 0
        || !end.isAfter(start)
        || (status.equals("active") && !end.isAfter(db.now())))
      throw new ApiException(400, "请检查售价、取货日期与时间");
    if (date.isAfter(db.now().toLocalDate().plusDays(7)))
      throw new ApiException(400, "最多提前 7 天发布余量");
    if (previous != null
        && (!start.equals(previous.get("pickupStart")) || !end.equals(previous.get("pickupEnd"))
            || !input.name().trim().equals(previous.get("name"))
            || !input.unit().trim().equals(previous.get("unit"))
            || !input.categoryId().equals(previous.get("categoryId")))
        && db.count(
                "SELECT COUNT(*) FROM order_lines l JOIN pickup_orders p ON p.id=l.order_id WHERE"
                    + " l.offer_id=? AND p.status IN ('pending','ready')",
                id)
            > 0)
      throw new ApiException(409, "该批次仍有预订，不能修改名称、分类、规格或取货时段");
    String image = input.image() == null ? "" : input.image().trim();
    if (!image.isEmpty()) {
      URI uri = URI.create(image);
      if (!"https".equals(uri.getScheme()) || uri.getHost() == null)
        throw new ApiException(400, "商品图片需要有效的 HTTPS 地址");
    }
    if (id == null) {
      id = db.id();
      db.update(
          "INSERT INTO"
              + " offers(id,store_id,category_id,name,description,unit,price,original_price,stock,pickup_start,pickup_end,image,status,created_at)"
              + " VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
          id,
          store.get("id"),
          input.categoryId(),
          input.name().trim(),
          input.description().trim(),
          input.unit().trim(),
          input.price(),
          input.originalPrice(),
          input.stock(),
          start,
          end,
          image,
          status,
          db.now());
    } else
      db.update(
          "UPDATE offers SET"
              + " category_id=?,name=?,description=?,unit=?,price=?,original_price=?,stock=?,pickup_start=?,pickup_end=?,image=?,status=?,version=version+1"
              + " WHERE id=?",
          input.categoryId(),
          input.name().trim(),
          input.description().trim(),
          input.unit().trim(),
          input.price(),
          input.originalPrice(),
          input.stock(),
          start,
          end,
          image,
          status,
          id);
    hub.changed();
    return id;
  }

  @Transactional
  public void deleteOffer(AuthService.Actor user, String id) {
    Map<String, Object> store = store(user);
    db.one("SELECT id FROM offers WHERE id=? AND store_id=? FOR UPDATE", id, store.get("id"));
    if (id.startsWith(DemoCatalog.OFFER_PREFIX)
        || db.count("SELECT COUNT(*) FROM order_lines WHERE offer_id=?", id) > 0)
      db.update("UPDATE offers SET status='hidden',version=version+1 WHERE id=?", id);
    else db.update("DELETE FROM offers WHERE id=?", id);
    hub.changed();
  }

  @Transactional
  public void favorite(AuthService.Actor user, String id, boolean wanted) {
    if (!user.role().equals("CUSTOMER")) throw new ApiException(403, "请使用顾客账号管理收藏");
    db.one("SELECT id FROM users WHERE id=? FOR UPDATE", user.id());
    if (wanted) {
      db.one("SELECT id FROM offers WHERE id=? AND status='active' AND pickup_end>?", id, db.now());
      if (db.count("SELECT COUNT(*) FROM favorites WHERE user_id=? AND offer_id=?", user.id(), id)
          == 0) db.update("INSERT INTO favorites(user_id,offer_id) VALUES(?,?)", user.id(), id);
    } else db.update("DELETE FROM favorites WHERE user_id=? AND offer_id=?", user.id(), id);
    hub.changedFor(user.id());
  }

  @Transactional
  public void clearExpiredFavorites(AuthService.Actor user) {
    db.update("DELETE FROM favorites WHERE user_id=? AND offer_id IN (SELECT id FROM offers WHERE pickup_end<=?)",
        user.id(), db.now());
    hub.changedFor(user.id());
  }

  @Transactional
  public void readNotifications(AuthService.Actor user, long through) {
    db.update("UPDATE notifications SET is_read=TRUE WHERE user_id=? AND sequence_no<=? AND is_read=FALSE",
        user.id(), through);
    hub.changedFor(user.id());
  }
}
