package cn.shihui;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class MarketplaceQuery {
  private final Database db;

  MarketplaceQuery(Database db) {
    this.db = db;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> state(AuthService.Actor actor) {
    Map<String, Object> result = new LinkedHashMap<>();
    boolean admin = actor != null && actor.role().equals("ADMIN");
    boolean customer = actor != null && actor.role().equals("CUSTOMER");
    boolean seller = actor != null && actor.role().equals("MERCHANT");
    result.put("categories", db.rows(admin ? """
        SELECT c.id,c.name,c.description,
          (SELECT COUNT(*) FROM offers o WHERE o.category_id=c.id) AS offer_count,
          (SELECT COUNT(*) FROM merchant_applications a WHERE a.category_id=c.id) AS application_count
        FROM categories c ORDER BY c.sort_order,c.id
        """ : "SELECT id,name,description FROM categories ORDER BY sort_order,id"));
    result.put("dashboard", admin ? Map.of(
        "pending", db.count("SELECT COUNT(*) FROM pickup_orders WHERE status='pending'"),
        "active", db.count("SELECT COUNT(*) FROM offers WHERE status='active' AND stock>0 AND pickup_end>?", db.now()))
        : null);
    result.put("offers", admin ? List.of() : offers(actor));
    OrderPage page = customer || seller ? orderPage(actor, null) : new OrderPage(List.of(), null);
    result.put("orders", page.orders());
    Map<String, Integer> orderCounts = new HashMap<>();
    if (customer || seller) {
      for (var row : db.rows("SELECT p.status,COUNT(*) AS amount FROM pickup_orders p WHERE "
          + orderScope(actor) + " GROUP BY p.status", actor.id()))
        orderCounts.put(Database.str(row, "status"), Database.number(row, "amount"));
    }
    result.put("orderCounts", orderCounts);
    result.put("historyCursor", page.next());
    result.put("archivedFavorites", customer ? db.rows("""
        SELECT o.id,o.name,s.name AS store_name,o.pickup_end<=? AS expired
        FROM favorites f JOIN offers o ON o.id=f.offer_id JOIN stores s ON s.id=o.store_id
        WHERE f.user_id=? AND (o.status<>'active' OR o.pickup_end<=?)
        """, db.now(), actor.id(), db.now()) : List.of());
    result.put("favorites", customer
        ? db.rows("SELECT offer_id FROM favorites WHERE user_id=?", actor.id()).stream()
            .map(r -> r.get("offerId")).toList()
        : List.of());
    List<Map<String, Object>> applications =
        !seller
            ? List.of()
            : db.rows(
                "SELECT"
                    + " id,revision,shop_name,contact_name,phone,category_id,address,status,note,submitted_at"
                    + " FROM merchant_applications WHERE user_id=?",
                actor.id());
    Map<String, Object> application = applications.isEmpty() ? null : applications.get(0);
    result.put("application", application);
    result.put("merchantStatus", application == null ? "none" : application.get("status"));
    List<Map<String, Object>> stores =
        !seller ? List.of() : db.rows("SELECT id FROM stores WHERE owner_id=?", actor.id());
    result.put("storeId", stores.isEmpty() ? null : stores.get(0).get("id"));
    result.put(
        "applications",
        admin
            ? db.rows(
                "SELECT"
                    + " id,revision,shop_name,contact_name,phone,category_id,address,status,note,submitted_at"
                    + " FROM merchant_applications ORDER BY submitted_at DESC")
            : List.of());
    result.put("notifications", actor == null ? List.of() : notifications(actor, Long.MAX_VALUE));
    result.put("unreadTotal", actor == null ? 0 :
        db.count("SELECT COUNT(*) FROM notifications WHERE user_id=? AND is_read=FALSE", actor.id()));
    result.put("user", actor);
    return result;
  }

  List<Map<String, Object>> offers(AuthService.Actor actor) {
    String columns =
        "SELECT o.*,s.name AS store_name,s.address,s.owner_id FROM offers o JOIN stores s ON"
            + " s.id=o.store_id ";
    List<Map<String, Object>> rows;
    if (actor != null && actor.role().equals("MERCHANT"))
      rows = db.rows(columns + "WHERE s.owner_id=? ORDER BY o.created_at DESC,o.id", actor.id());
    else
      rows =
          db.rows(
              columns + "WHERE o.status='active' AND o.pickup_end>? ORDER BY o.created_at DESC,o.id",
              db.now());
    for (Map<String, Object> row : rows) {
      LocalDateTime start = Database.time(row, "pickupStart"),
          end = Database.time(row, "pickupEnd");
      row.put("pickupDate", start.toLocalDate().toString());
      row.put("pickupStart", start.format(DateTimeFormatter.ofPattern("HH:mm")));
      row.put("pickupEnd", end.format(DateTimeFormatter.ofPattern("HH:mm")));
      row.put(
          "cutoffLabel",
          start.toLocalDate() + " " + end.format(DateTimeFormatter.ofPattern("HH:mm")) + " 前取");
      row.put("distance", "门店自提");
      row.remove("ownerId");
    }
    return rows;
  }

  List<Map<String, Object>> notifications(AuthService.Actor actor, long before) {
    return db.rows("""
        SELECT id,sequence_no,title,message,link,is_read,created_at FROM notifications
        WHERE user_id=? AND sequence_no<? ORDER BY sequence_no DESC LIMIT 100
        """, actor.id(), before);
  }

  private String orderScope(AuthService.Actor actor) {
    return switch (actor.role()) {
      case "MERCHANT" -> "p.store_id IN (SELECT id FROM stores WHERE owner_id=?)";
      case "CUSTOMER" -> "p.user_id=?";
      default -> throw ApiException.missing();
    };
  }

  record OrderPage(List<Map<String, Object>> orders, String next) {}

  // The first page always includes every open pickup. Only closed orders use the cursor.
  @Transactional(readOnly = true)
  public OrderPage orderPage(AuthService.Actor actor, String before) {
    String scope = orderScope(actor);
    String select = """
        SELECT p.id,p.user_id,p.store_id,p.store_name,p.store_phone,p.address,p.created_at,
               p.pickup_start,p.pickup_end,p.status,p.pickup_code
        FROM pickup_orders p WHERE
        """ + scope;
    String sort = " ORDER BY p.created_at DESC,p.id DESC";
    List<Map<String, Object>> rows = new ArrayList<>();
    List<Object> args = new ArrayList<>();
    args.add(actor.id());
    String history = select + " AND p.status NOT IN ('pending','ready')";
    if (before == null) {
      rows.addAll(db.rows(select + " AND p.status IN ('pending','ready')" + sort, actor.id()));
    } else {
      var cursor = db.one("SELECT p.created_at FROM pickup_orders p WHERE " + scope + " AND p.id=?",
          actor.id(), before);
      history += " AND (p.created_at<? OR (p.created_at=? AND p.id<?))";
      args.add(cursor.get("createdAt"));
      args.add(cursor.get("createdAt"));
      args.add(before);
    }
    var closed = db.rows(history + sort + " LIMIT 31", args.toArray());
    String next = closed.size() > 30 ? Database.str(closed.get(29), "id") : null;
    rows.addAll(closed.subList(0, Math.min(closed.size(), 30)));
    if (rows.isEmpty()) return new OrderPage(rows, null);
    Map<Object, List<Map<String, Object>>> linesByOrder = new HashMap<>();
    for (int offset = 0; offset < rows.size(); offset += 200) {
      var ids = rows.subList(offset, Math.min(offset + 200, rows.size())).stream()
          .map(row -> row.get("id")).toArray();
      String placeholders = String.join(",", Collections.nCopies(ids.length, "?"));
      for (var line : db.rows(
          "SELECT order_id,offer_id,category_id,name,unit,price,quantity,image FROM order_lines"
              + " WHERE order_id IN (" + placeholders + ") ORDER BY id", ids)) {
        Object orderId = line.remove("orderId");
        linesByOrder.computeIfAbsent(orderId, id -> new ArrayList<>()).add(line);
      }
    }
    var now = db.now();
    for (var row : rows) {
      LocalDateTime start = Database.time(row, "pickupStart"), end = Database.time(row, "pickupEnd");
      boolean showCode = actor.id().equals(row.get("userId")) && "ready".equals(row.get("status"))
          && end.isAfter(now);
      row.put("code", showCode ? row.get("pickupCode") : "");
      row.remove("pickupCode");
      row.put("pickupDate", start.toLocalDate().toString());
      row.put("pickupStart", start.format(DateTimeFormatter.ofPattern("HH:mm")));
      row.put("pickupEnd", end.format(DateTimeFormatter.ofPattern("HH:mm")));
      row.put("lines", linesByOrder.getOrDefault(row.get("id"), List.of()));
    }
    return new OrderPage(rows, next);
  }
}
