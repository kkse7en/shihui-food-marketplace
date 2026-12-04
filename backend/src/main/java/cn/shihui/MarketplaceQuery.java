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
    result.put(
        "categories", db.rows("SELECT id,name,description FROM categories ORDER BY sort_order,id"));
    result.put("offers", offers(actor));
    result.put("orders", actor == null ? List.of() : orders(actor));
    result.put(
        "favorites",
        actor == null
            ? List.of()
            : db.rows("SELECT offer_id FROM favorites WHERE user_id=?", actor.id()).stream()
                .map(r -> r.get("offerId"))
                .toList());
    List<Map<String, Object>> applications =
        actor == null
            ? List.of()
            : db.rows(
                "SELECT"
                    + " id,shop_name,contact_name,phone,category_id,address,status,note,submitted_at"
                    + " FROM merchant_applications WHERE user_id=?",
                actor.id());
    Map<String, Object> application = applications.isEmpty() ? null : applications.get(0);
    result.put("application", application);
    result.put("merchantStatus", application == null ? "none" : application.get("status"));
    List<Map<String, Object>> stores =
        actor == null ? List.of() : db.rows("SELECT id FROM stores WHERE owner_id=?", actor.id());
    result.put("storeId", stores.isEmpty() ? null : stores.get(0).get("id"));
    result.put(
        "applications",
        actor != null && actor.role().equals("ADMIN")
            ? db.rows(
                "SELECT"
                    + " id,shop_name,contact_name,phone,category_id,address,status,note,submitted_at"
                    + " FROM merchant_applications ORDER BY submitted_at DESC")
            : List.of());
    result.put(
        "notifications",
        actor == null
            ? List.of()
            : db.rows(
                "SELECT id,title,message,link,is_read,created_at FROM notifications WHERE user_id=?"
                    + " ORDER BY created_at DESC LIMIT 100",
                actor.id()));
    result.put("user", actor);
    return result;
  }

  List<Map<String, Object>> offers(AuthService.Actor actor) {
    String columns =
        "SELECT o.*,s.name AS store_name,s.address,s.owner_id FROM offers o JOIN stores s ON"
            + " s.id=o.store_id ";
    List<Map<String, Object>> rows;
    if (actor != null && actor.role().equals("ADMIN"))
      rows = db.rows(columns + "ORDER BY o.created_at DESC");
    else if (actor != null)
      rows =
          db.rows(
              columns
                  + "WHERE (o.status='active' AND o.pickup_end>?) OR s.owner_id=? ORDER BY"
                  + " o.created_at DESC",
              db.now(),
              actor.id());
    else
      rows =
          db.rows(
              columns + "WHERE o.status='active' AND o.pickup_end>? ORDER BY o.created_at DESC",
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

  List<Map<String, Object>> orders(AuthService.Actor actor) {
    String from = " FROM pickup_orders p JOIN stores s ON s.id=p.store_id";
    boolean admin = actor.role().equals("ADMIN");
    String scope = admin ? "" : " WHERE p.user_id=? OR s.owner_id=?";
    Object[] params = admin ? new Object[0] : new Object[] {actor.id(), actor.id()};
    List<Map<String, Object>> rows =
        db.rows("SELECT p.*" + from + scope + " ORDER BY p.created_at DESC", params);
    if (rows.isEmpty()) return rows;

    Map<Object, List<Map<String, Object>>> linesByOrder = new HashMap<>();
    for (Map<String, Object> line :
        db.rows(
            "SELECT l.order_id,l.offer_id,l.category_id,l.name,l.unit,l.price,l.quantity,l.image"
                + from + " JOIN order_lines l ON l.order_id=p.id" + scope + " ORDER BY l.id",
            params)) {
      Object orderId = line.remove("orderId");
      linesByOrder.computeIfAbsent(orderId, id -> new ArrayList<>()).add(line);
    }
    for (Map<String, Object> row : rows) {
      boolean customer = actor.id().equals(row.get("userId"));
      row.put("code", customer && "ready".equals(row.get("status")) ? row.get("pickupCode") : "");
      LocalDateTime start = Database.time(row, "pickupStart"),
          end = Database.time(row, "pickupEnd");
      row.put("pickupDate", start.toLocalDate().toString());
      row.put("pickupStart", start.format(DateTimeFormatter.ofPattern("HH:mm")));
      row.put("pickupEnd", end.format(DateTimeFormatter.ofPattern("HH:mm")));
      row.put("lines", linesByOrder.getOrDefault(row.get("id"), List.of()));
      row.remove("pickupCode");
      row.remove("requestKey");
      row.remove("verifyAttempts");
      row.remove("verifyLockedUntil");
    }
    return rows;
  }
}
