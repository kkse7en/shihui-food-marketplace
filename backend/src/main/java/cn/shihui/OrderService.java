package cn.shihui;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
class OrderService {
  private record ReservationLine(
      Map<String, Object> offer, String storeId, LocalDateTime start, LocalDateTime end, int quantity) {}

  private static final class PickupGroup {
    private final String storeId;
    private final LocalDateTime end;
    private LocalDateTime start;
    private final List<ReservationLine> lines = new ArrayList<>();

    PickupGroup(ReservationLine line) {
      storeId = line.storeId();
      end = line.end();
      start = line.start();
    }

    void add(ReservationLine line) {
      lines.add(line);
      if (line.start().isAfter(start)) start = line.start();
    }
  }

  private final Database db;
  private final EventHub hub;
  private final ManagementService management;
  private final TransactionTemplate transactions;
  private final SecureRandom random = new SecureRandom();

  OrderService(
      Database db, EventHub hub, ManagementService management, TransactionTemplate transactions) {
    this.db = db;
    this.hub = hub;
    this.management = management;
    this.transactions = transactions;
  }

  @Transactional
  public String create(AuthService.Actor user, OrderInput input) {
    lockCustomer(user);
    List<Map<String, Object>> previous =
        db.rows(
            "SELECT id FROM pickup_orders WHERE user_id=? AND request_key=?",
            user.id(),
            input.requestKey());
    if (!previous.isEmpty()) return Database.str(previous.get(0), "id");
    List<ReservationLine> lines = lockOffers(input);
    if (lines.stream().map(ReservationLine::storeId).distinct().count() > 1)
      throw new ApiException(400, "一笔订单只能预订同一家门店");
    List<PickupGroup> groups = groupByPickup(lines);
    if (groups.size() != 1) throw new ApiException(400, "商品的取货时段不重合，请分开预订");
    String id = createPickupOrder(user, groups.get(0), input.requestKey(), null);
    hub.changed();
    return id;
  }

  @Transactional
  public List<String> checkout(AuthService.Actor user, OrderInput input) {
    lockCustomer(user);
    List<String> previous = db.rows(
            "SELECT id FROM pickup_orders WHERE user_id=? AND checkout_key=? ORDER BY id",
            user.id(), input.requestKey()).stream()
        .map(row -> Database.str(row, "id")).toList();
    if (!previous.isEmpty()) return previous;
    List<String> ids = new ArrayList<>();
    for (PickupGroup group : groupByPickup(lockOffers(input))) {
      ids.add(createPickupOrder(user, group, db.id(), input.requestKey()));
    }
    hub.changed();
    return ids.stream().sorted().toList();
  }

  private void lockCustomer(AuthService.Actor user) {
    if (!user.role().equals("CUSTOMER")) throw new ApiException(403, "请使用顾客账号预订好食");
    db.one("SELECT id FROM users WHERE id=? FOR UPDATE", user.id());
  }

  private List<ReservationLine> lockOffers(OrderInput input) {
    Map<String, OrderLineInput> requested = new TreeMap<>();
    for (OrderLineInput line : input.lines()) {
      if (requested.putIfAbsent(line.offerId(), line) != null)
        throw new ApiException(400, "同一商品不能重复传入");
    }
    List<ReservationLine> offers = new ArrayList<>();
    for (OrderLineInput line : requested.values()) {
      Map<String, Object> offer =
          db.one("SELECT * FROM offers WHERE id=? FOR UPDATE", line.offerId());
      if (!"active".equals(offer.get("status"))
          || !Database.time(offer, "pickupEnd").isAfter(db.now())
          || Database.number(offer, "stock") < line.quantity())
        throw new ApiException(409, "商品已售罄、下架或超过取货时间，请核对购物袋");
      if (line.expectedPrice() != null
          && line.expectedPrice().compareTo((BigDecimal) offer.get("price")) != 0)
        throw new ApiException(409, "商品价格已变化，请核对购物袋后再预订");
      offers.add(new ReservationLine(offer, Database.str(offer, "storeId"),
          Database.time(offer, "pickupStart"), Database.time(offer, "pickupEnd"), line.quantity()));
    }
    return offers;
  }

  private List<PickupGroup> groupByPickup(List<ReservationLine> lines) {
    List<PickupGroup> groups = new ArrayList<>();
    Map<String, PickupGroup> latestByStore = new HashMap<>();
    // Each group's earliest cutoff defines whether a later-ending line can join it.
    for (ReservationLine line : lines.stream().sorted(Comparator.comparing(ReservationLine::end)).toList()) {
      PickupGroup group = latestByStore.get(line.storeId());
      if (group == null || !line.start().isBefore(group.end)) {
        group = new PickupGroup(line);
        groups.add(group);
        latestByStore.put(line.storeId(), group);
      }
      group.add(line);
    }
    return groups;
  }

  private String createPickupOrder(
      AuthService.Actor user, PickupGroup group, String requestKey, String checkoutKey) {
    Map<String, Object> store = db.one("SELECT * FROM stores WHERE id=?", group.storeId);
    if (user.id().equals(store.get("ownerId"))) throw new ApiException(400, "不能预订自己门店的商品");
    String phone =
        Database.str(
            db.one("SELECT phone FROM merchant_applications WHERE user_id=?", store.get("ownerId")),
            "phone");
    String id = "SH" + db.id().replace("-", "");
    String code = String.format("%06d", random.nextInt(1_000_000));
    db.update(
        "INSERT INTO"
            + " pickup_orders(id,user_id,store_id,store_name,address,store_phone,pickup_start,pickup_end,created_at,status,pickup_code,request_key,checkout_key)"
            + " VALUES(?,?,?,?,?,?,?,?,?,'pending',?,?,?)",
        id,
        user.id(),
        group.storeId,
        store.get("name"),
        store.get("address"),
        phone,
        group.start,
        group.end,
        db.now(),
        code,
        requestKey,
        checkoutKey);
    for (ReservationLine line : group.lines) {
      Map<String, Object> offer = line.offer();
      int quantity = line.quantity();
      db.update(
          "UPDATE offers SET stock=stock-?,version=version+1 WHERE id=?",
          quantity,
          offer.get("id"));
      db.update(
          "INSERT INTO order_lines(id,order_id,offer_id,category_id,name,unit,price,quantity,image)"
              + " VALUES(?,?,?,?,?,?,?,?,?)",
          db.id(),
          id,
          offer.get("id"),
          offer.get("categoryId"),
          offer.get("name"),
          offer.get("unit"),
          offer.get("price"),
          quantity,
          offer.get("image"));
    }
    management.notifyUser(
        Database.str(store, "ownerId"),
        "收到新的预订",
        user.displayName() + " 预订了 " + group.lines.size() + " 款好食，请及时确认",
        "/seller");
    management.notifyUser(user.id(), "预订已提交", store.get("name") + " 将为你确认余量", "/orders");
    return id;
  }

  @Transactional
  public void transition(AuthService.Actor user, String id, String target) {
    Map<String, Object> order = db.one("SELECT * FROM pickup_orders WHERE id=? FOR UPDATE", id);
    Map<String, Object> store = db.one("SELECT * FROM stores WHERE id=?", order.get("storeId"));
    String status = Database.str(order, "status");
    boolean customer = user.id().equals(order.get("userId")),
        merchant = user.id().equals(store.get("ownerId"));
    if (!customer && !merchant) throw ApiException.missing();
    if (target.equals("cancelled")) {
      if (!customer) throw new ApiException(403, "只有预订人可以取消订单");
      if (!List.of("pending", "ready").contains(status)) throw new ApiException(409, "这笔订单现在不能取消");
    } else {
      if (!merchant) throw new ApiException(403, "只有所属门店可以处理订单");
      if (target.equals("expired")) {
        if (!List.of("pending", "ready").contains(status)
            || Database.time(order, "pickupEnd").isAfter(db.now()))
          throw new ApiException(409, "尚未超过取货时间或订单已结束");
      } else if (!status.equals("pending") || !List.of("ready", "rejected").contains(target))
        throw new ApiException(409, "订单状态已变化，请刷新后重试");
    }
    if (!target.equals("expired") && !Database.time(order, "pickupEnd").isAfter(db.now()))
      throw new ApiException(409, "订单已超过取货时间");
    setStatus(order, target);
  }

  @Transactional
  public String verify(AuthService.Actor user, String id, String code) {
    Map<String, Object> order = db.one("SELECT * FROM pickup_orders WHERE id=? FOR UPDATE", id);
    Map<String, Object> store = db.one("SELECT * FROM stores WHERE id=?", order.get("storeId"));
    if (!user.id().equals(store.get("ownerId"))) throw ApiException.missing();
    if (!"ready".equals(order.get("status"))) throw new ApiException(409, "只有待取货订单可以核销，请勿重复操作");
    if (db.now().isBefore(Database.time(order, "pickupStart"))
        || !Database.time(order, "pickupEnd").isAfter(db.now()))
      throw new ApiException(409, "请在订单约定的取货时段内核销");
    LocalDateTime locked = (LocalDateTime) order.get("verifyLockedUntil");
    if (locked != null && locked.isAfter(db.now())) return "尝试次数过多，请 5 分钟后重试";
    boolean matches =
        MessageDigest.isEqual(
            code.getBytes(StandardCharsets.UTF_8),
            Database.str(order, "pickupCode").getBytes(StandardCharsets.UTF_8));
    if (!matches) {
      int attempts = (locked != null ? 0 : Database.number(order, "verifyAttempts")) + 1;
      db.update(
          "UPDATE pickup_orders SET verify_attempts=?,verify_locked_until=? WHERE id=?",
          attempts,
          attempts >= 5 ? db.now().plusMinutes(5) : null,
          id);
      // Return the validation result so failed-attempt counters still commit.
      return attempts >= 5 ? "尝试次数过多，请 5 分钟后重试" : "取货码不匹配，请核对顾客订单";
    }
    db.update(
        "INSERT INTO pickup_verifications(id,order_id,operator_id,created_at) VALUES(?,?,?,?)",
        db.id(),
        id,
        user.id(),
        db.now());
    setStatus(order, "completed");
    return null;
  }

  private void release(Map<String, Object> order) {
    for (Map<String, Object> line :
        db.rows(
            "SELECT offer_id,quantity FROM order_lines WHERE order_id=? ORDER BY offer_id",
            order.get("id"))) {
      Map<String, Object> offer =
          db.one("SELECT pickup_end FROM offers WHERE id=? FOR UPDATE", line.get("offerId"));
      if (Database.time(offer, "pickupEnd").isAfter(db.now()))
        db.update(
            "UPDATE offers SET stock=stock+?,version=version+1 WHERE id=?",
            line.get("quantity"),
            line.get("offerId"));
    }
  }

  private void setStatus(Map<String, Object> order, String status) {
    if (status.equals("cancelled") || status.equals("rejected") || status.equals("expired"))
      release(order);
    db.update("UPDATE pickup_orders SET status=? WHERE id=?", status, order.get("id"));
    String title =
        switch (status) {
          case "ready" -> "商家已确认，可以按时取货";
          case "completed" -> "取货已完成";
          case "cancelled" -> "预订已取消";
          case "rejected" -> "商家暂时无法接单";
          default -> "订单已超过取货时间";
        };
    String owner =
        Database.str(
            db.one("SELECT owner_id FROM stores WHERE id=?", order.get("storeId")), "ownerId");
    management.notifyUser(
        Database.str(order, "userId"),
        title,
        status.equals("ready")
            ? order.get("storeName") + " · 取货码已生成，请在我的订单查看取货码、门店地址和约定时段"
            : order.get("storeName") + " · 订单 " + order.get("id"),
        "/orders");
    management.notifyUser(owner, title, "订单 " + order.get("id"), "/seller");
    hub.changed();
  }

  public void expire() {
    for (Map<String, Object> entry :
        db.rows(
            "SELECT id FROM pickup_orders WHERE status IN ('pending','ready') AND pickup_end<=?"
                + " ORDER BY pickup_end LIMIT 100",
            db.now())) {
      transactions.executeWithoutResult(
          tx -> {
            Map<String, Object> order =
                db.one("SELECT * FROM pickup_orders WHERE id=? FOR UPDATE", entry.get("id"));
            if (List.of("pending", "ready").contains(order.get("status"))
                && !Database.time(order, "pickupEnd").isAfter(db.now()))
              setStatus(order, "expired");
          });
    }
  }
}
