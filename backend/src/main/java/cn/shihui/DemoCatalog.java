package cn.shihui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(1)
@ConditionalOnProperty(name = "app.refresh-demo-catalog", havingValue = "true")
class DemoCatalog implements CommandLineRunner {
  static final String OFFER_PREFIX = "demo-day-";
  private static final List<LocalTime> BOUNDARIES =
      List.of(LocalTime.MIDNIGHT, LocalTime.NOON, LocalTime.of(19, 0), LocalTime.of(23, 59));

  private final Database db;
  private final EventHub hub;
  private final JsonNode templates;

  DemoCatalog(Database db, EventHub hub, ObjectMapper json) throws IOException {
    this.db = db;
    this.hub = hub;
    try (var stream = new ClassPathResource("demo-data.json").getInputStream()) {
      templates = json.readTree(stream).get("offers");
    }
  }

  @Override
  @Transactional
  public void run(String... args) {
    refresh();
  }

  @Scheduled(cron = "0 0 0 * * *", zone = "${app.zone}")
  @Transactional
  public void refresh() {
    Map<String, String> stores = new HashMap<>();
    // Lock demo stores in a stable order so two application instances cannot publish the same batch.
    for (var store : db.rows(
        "SELECT id,name FROM stores WHERE id LIKE 'demo-store-%' AND owner_id LIKE 'demo-merchant-%'"
            + " ORDER BY id FOR UPDATE")) {
      stores.put(Database.str(store, "name"), Database.str(store, "id"));
    }
    if (stores.isEmpty()) return;

    LocalDateTime now = db.now();
    int added = 0;
    for (int day = 0; day <= 1; day++) {
      var date = now.toLocalDate().plusDays(day);
      for (int index = 0; index < templates.size(); index++) {
        var offer = templates.get(index);
        int slot = index % (BOUNDARIES.size() - 1);
        var end = date.atTime(BOUNDARIES.get(slot + 1));
        if (!end.isAfter(now)) continue;
        String store = stores.get(offer.get("storeName").asText());
        if (store == null) continue;
        String id = OFFER_PREFIX + date.format(DateTimeFormatter.BASIC_ISO_DATE)
            + "-" + offer.get("id").asText();
        added += publish(id, store, offer, date.atTime(BOUNDARIES.get(slot)), end, now);
      }
    }
    if (added > 0) hub.changed();
  }

  private int publish(
      String id, String store, JsonNode offer, LocalDateTime start, LocalDateTime end,
      LocalDateTime now) {
    return db.update(
        """
        INSERT INTO offers(id,store_id,category_id,name,description,unit,price,original_price,
                           stock,pickup_start,pickup_end,image,featured,surprise,status,created_at)
        SELECT ?,?,c.id,?,?,?,?,?,?,?,?,?,?,?,'active',?
        FROM categories c WHERE c.id=? AND NOT EXISTS (SELECT 1 FROM offers WHERE id=?)
        """,
        id, store, offer.get("name").asText() + "（演示）",
        "演示商品，仅用于体验预订流程，请勿实际到店。" + offer.get("description").asText(),
        offer.get("unit").asText(), offer.get("price").decimalValue(),
        offer.get("originalPrice").decimalValue(), offer.get("stock").intValue(),
        start, end, offer.get("image").asText(), offer.path("featured").asBoolean(),
        offer.path("surprise").asBoolean(), now, offer.get("categoryId").asText(), id);
  }
}
