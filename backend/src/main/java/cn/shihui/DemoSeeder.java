package cn.shihui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(0)
class DemoSeeder implements CommandLineRunner {
  private final Database db;
  private final ObjectMapper json;
  private final PasswordEncoder passwords;
  private final boolean enabled;
  private final String password;

  DemoSeeder(
      Database db,
      ObjectMapper json,
      PasswordEncoder passwords,
      @Value("${app.seed-demo}") boolean enabled,
      @Value("${app.demo-password}") String password) {
    this.db = db;
    this.json = json;
    this.passwords = passwords;
    this.enabled = enabled;
    this.password = password;
  }

  @Override
  @Transactional
  public void run(String... args) throws Exception {
    if (!enabled || db.count("SELECT COUNT(*) FROM users") > 0) return;
    if (password.length() < 10)
      throw new IllegalStateException(
          "Set DEMO_PASSWORD (at least 10 characters) when SEED_DEMO=true");
    String hash = passwords.encode(password);
    user("demo-customer", "customer", "顾客小拾", "CUSTOMER", hash);
    user("demo-admin", "admin", "平台管理员", "ADMIN", hash);
    JsonNode seed = json.readTree(new ClassPathResource("demo-data.json").getInputStream());
    int index = 0;
    for (JsonNode category : seed.get("categories"))
      db.update(
          "INSERT INTO categories(id,name,description,sort_order) VALUES(?,?,?,?)",
          category.get("id").asText(),
          category.get("name").asText(),
          category.get("description").asText(),
          index++);
    Map<String, String> stores = new LinkedHashMap<>();
    LocalDate date = db.now().toLocalDate();
    // Sample batches are fixed to their creation date and never silently renewed.
    for (JsonNode offer : seed.get("offers")) {
      String name = offer.get("storeName").asText(), store = stores.get(name);
      if (store == null) {
        int n = stores.size() + 1;
        store = "demo-store-" + n;
        stores.put(name, store);
        String owner = "demo-merchant-" + n;
        user(owner, n == 2 ? "merchant" : "shop" + n, name, "MERCHANT", hash);
        db.update(
            "INSERT INTO"
                + " merchant_applications(id,user_id,shop_name,contact_name,phone,category_id,address,status,note,submitted_at)"
                + " VALUES(?,?,?,?,?,?,?,'approved','本地示例门店',?)",
            "demo-application-" + n,
            owner,
            name,
            "店长",
            "13800000000",
            offer.get("categoryId").asText(),
            offer.get("address").asText(),
            db.now());
        db.update(
            "INSERT INTO stores(id,owner_id,name,address) VALUES(?,?,?,?)",
            store,
            owner,
            name,
            offer.get("address").asText());
      }
      db.update(
          "INSERT INTO"
              + " offers(id,store_id,category_id,name,description,unit,price,original_price,stock,pickup_start,pickup_end,image,featured,surprise,status,created_at)"
              + " VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,'active',?)",
          offer.get("id").asText(),
          store,
          offer.get("categoryId").asText(),
          offer.get("name").asText(),
          offer.get("description").asText(),
          offer.get("unit").asText(),
          offer.get("price").decimalValue(),
          offer.get("originalPrice").decimalValue(),
          offer.get("stock").intValue(),
          date.atTime(LocalTime.parse(offer.get("pickupStart").asText())),
          date.atTime(LocalTime.parse(offer.get("pickupEnd").asText())),
          offer.get("image").asText(),
          offer.path("featured").asBoolean(),
          offer.path("surprise").asBoolean(),
          db.now());
    }
  }

  private void user(String id, String username, String name, String role, String hash) {
    db.update(
        "INSERT INTO users(id,username,password_hash,display_name,role) VALUES(?,?,?,?,?)",
        id,
        username,
        hash,
        name,
        role);
  }
}
