package cn.shihui;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

  private static final Logger log = LoggerFactory.getLogger(OrderService.class);
  private final ObjectMapper json;
  private final Database db;
  private final EventHub hub;
  private final ManagementService management;
  private final TransactionTemplate transactions;
  private final SecureRandom random = new SecureRandom();

  OrderService(
      Database db, EventHub hub, ManagementService management, TransactionTemplate transactions, ObjectMapper json) {
    this.json = json;
    this.db = db;
    this.hub = hub;
    this.management = management;
    this.transactions = transactions;
  }

  @Transactional
  public String create(AuthService.Actor user, OrderInput input) {
    lockCustomer(user);
    String digest = digest(input);
    List<String> previous = previousOrders(user, input.requestKey(), digest, false);
    if (!previous.isEmpty()) return previous.get(0);
    List<ReservationLine> lines = lockOffers(input);
    if (lines.stream().map(ReservationLine::storeId).distinct().count() > 1)
      throw new ApiException(400, "一笔订单只能预订同一家门店");
    List<PickupGroup> groups = groupByPickup(lines);
    if (groups.size() != 1) throw new ApiException(400, "商品的取货时段不重合，请分开预订");
    String id = createPickupOrder(user, groups.get(0), input.requestKey(), null, digest);
    hub.changed();
    return id;
  }

  @Transactional
  public List<String> checkout(AuthService.Actor user, OrderInput input) {
    lockCustomer(user);
    if (input.lines().stream().anyMatch(line -> line.expectedPrice() == null || line.expectedOffer() == null))
      throw new ApiException(400, "请刷新购物袋，确认价格、规格与取货时段", "QUOTE_REQUIRED");
    String digest = digest(input);
    List<String> previous = previousOrders(user, input.requestKey(), digest, true);
    if (!previous.isEmpty()) return previous;
    List<String> ids = new ArrayList<>();
    for (PickupGroup group : groupByPickup(lockOffers(input))) {
      ids.add(createPickupOrder(user, group, db.id(), input.requestKey(), digest));
    }
    hub.changed();
    return ids.stream().sorted().toList();
  }

  // Retries can reorder the lines or use a different decimal scale.
  private String digest(OrderInput input) {
    var lines = input.lines().stream()
        .sorted(Comparator.comparing(OrderLineInput::offerId))
        .map(l -> new OrderLineInput(l.offerId(), l.quantity(),
            l.expectedPrice() == null ? null : l.expectedPrice().setScale(2), l.expectedOffer()))
        .toList();
    try {
      byte[] hash = MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(lines));
      return HexFormat.of().formatHex(hash);
    } catch (NoSuchAlgorithmException | JsonProcessingException e) {
      throw new IllegalStateException("Cannot fingerprint order", e);
    }
  }

  private List<String> previousOrders(
      AuthService.Actor user, String key, String digest, boolean checkout) {
    String scope = checkout ? "checkout_key=?" : "request_key=? AND checkout_key IS NULL";
    var rows = db.rows("SELECT id,request_digest FROM pickup_orders WHERE user_id=? AND "
        + scope + " ORDER BY id", user.id(), key);
    if (rows.stream().anyMatch(row -> !digest.equals(row.get("requestDigest"))))
      throw new ApiException(409, "这次预订与已提交的内容不同，请先核对订单", "REQUEST_CONFLICT");
    return rows.stream().map(row -> Database.str(row, "id")).toList();
  }

  private void checkTerms(OrderLineInput line, Map<String, Object> offer) {
    if (line.expectedPrice() != null
        && line.expectedPrice().compareTo((BigDecimal) offer.get("price")) != 0)
      throw new ApiException(409, "商品价格已变化，请核对购物袋后再预订", "PRICE_CHANGED");
    ExpectedOffer expected = line.expectedOffer();
    if (expected == null) return; // Legacy single-store orders
    LocalDateTime start = Database.time(offer, "pickupStart");
    LocalDateTime end = Database.time(offer, "pickupEnd");
    if (!expected.pickupDate().equals(start.toLocalDate().toString())
        || !expected.pickupStart().equals(start.toLocalTime().toString())
        || !expected.pickupEnd().equals(end.toLocalTime().toString())
        || !expected.name().equals(offer.get("name")) || !expected.unit().equals(offer.get("unit")))
      throw new ApiException(409, "商品、规格或取货时间已变化，请重新确认", "TERMS_CHANGED");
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
      checkTerms(line, offer);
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
      AuthService.Actor user, PickupGroup group, String requestKey, String checkoutKey, String digest) {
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
            + " pickup_orders(id,user_id,store_id,store_name,address,store_phone,pickup_start,pickup_end,created_at,status,pickup_code,request_key,checkout_key,request_digest)"
            + " VALUES(?,?,?,?,?,?,?,?,?,'pending',?,?,?,?)",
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
        checkoutKey,
        digest);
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
    if ("ready".equals(target)) {
      hub.changedFor(Database.str(order, "userId"));
      hub.changedFor(user.id());
      hub.changedForRole("ADMIN");
    } else hub.changed();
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
    hub.changedFor(Database.str(order, "userId"));
    hub.changedFor(user.id());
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
  }

  // Bound scheduler work and isolate a failed order from the rest of the queue.
  public void expire() {
    final LocalDateTime cutoff = db.now();
    final long started = System.nanoTime();
    boolean changed = false;
    try {
      for (String status : List.of("pending", "ready")) {
        LocalDateTime cursorTime = null;
        String cursorId = null;
        for (int batch = 0; batch < 10; batch++) {
          String sql = "SELECT id,pickup_end FROM pickup_orders WHERE status=? AND pickup_end<=?";
          String sort = " ORDER BY pickup_end,id LIMIT 100";
          var entries = cursorTime == null
              ? db.rows(sql + sort, status, cutoff)
              : db.rows(sql + " AND (pickup_end>? OR (pickup_end=? AND id>?))" + sort,
                  status, cutoff, cursorTime, cursorTime, cursorId);
          for (var entry : entries) {
            cursorId = Database.str(entry, "id");
            cursorTime = Database.time(entry, "pickupEnd");
            try {
              changed |= Boolean.TRUE.equals(transactions.execute(tx -> expireOne(entry.get("id"), cutoff)));
            } catch (RuntimeException e) {
              log.error("Failed to expire order {}", cursorId, e);
            }
          }
          if (entries.size() < 100 || System.nanoTime() - started >= 20_000_000_000L) break;
        }
      }
    } finally {
      if (changed) hub.changed();
    }
  }

  private boolean expireOne(Object id, LocalDateTime cutoff) {
    var order = db.one("SELECT * FROM pickup_orders WHERE id=? FOR UPDATE", id);
    if (!List.of("pending", "ready").contains(order.get("status"))
        || Database.time(order, "pickupEnd").isAfter(cutoff)) return false;
    setStatus(order, "expired");
    return true;
  }
}
