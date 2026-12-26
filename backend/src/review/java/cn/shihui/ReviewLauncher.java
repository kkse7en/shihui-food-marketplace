package cn.shihui;

import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("review")
class ReviewLauncher {
  private static final String[] PAGES = {"/", "/login", "/cart", "/favorites", "/orders",
      "/seller", "/admin", "/profile", "/index.html", "/assets/**"};

  public static void main(String[] args) {
    if (!new ClassPathResource("static/index.html").exists())
      throw new IllegalStateException("Run npm ci and npm run build before packaging.");
    String password = UUID.randomUUID().toString().replace("-", "").substring(0, 14);
    SpringApplication.run(ShihuiApplication.class,
        "--spring.config.location=classpath:/application.yml",
        "--spring.profiles.active=review", "--server.address=127.0.0.1", "--server.port=18080",
        "--spring.datasource.url=jdbc:h2:mem:shihui_review;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "--spring.datasource.username=sa", "--spring.datasource.password=",
        "--spring.flyway.enabled=true", "--server.servlet.session.cookie.secure=false",
        "--server.servlet.session.cookie.name=SHIHUI_REVIEW",
        "--app.seed-demo=true", "--app.refresh-demo-catalog=true", "--app.demo-password=" + password,
        "--app.admin-review-token=", "--app.admin-review-expires=0", "--app.jobs-enabled=true");
    System.out.println("\nhttp://127.0.0.1:18080/");
    System.out.println("Accounts: customer / merchant / admin / shop1 / campusshop");
    System.out.println("Temporary password: " + password);
    System.out.println("Ctrl+C to stop and clear data.\n");
  }

  @Bean
  @Order(1)
  SecurityFilterChain staticPages(HttpSecurity http) throws Exception {
    return http.securityMatcher(PAGES).authorizeHttpRequests(a ->
        a.requestMatchers(HttpMethod.GET, PAGES).permitAll().anyRequest().denyAll()).build();
  }

  @GetMapping(value = {"/", "/login", "/cart", "/favorites", "/orders", "/seller", "/admin", "/profile"},
      produces = "text/html;charset=UTF-8")
  Resource home() {
    return new ClassPathResource("static/index.html");
  }

  @Bean
  @Order(2)
  CommandLineRunner reviewExamples(Database db, ManagementService management) {
    return ignored -> {
      try (var conn = java.util.Objects.requireNonNull(db.jdbc.getDataSource()).getConnection()) {
        if (!"jdbc:h2:mem:shihui_review".equals(conn.getMetaData().getURL()))
          throw new IllegalStateException("The demo requires an isolated H2 database.");
      }
      db.update("UPDATE offers SET image=''");
      db.update("UPDATE merchant_applications SET phone=''");
      db.update("INSERT INTO users(id,username,password_hash,display_name,role) "
          + "SELECT 'demo-new-shop','campusshop',password_hash,'校园烘焙社','MERCHANT' FROM users WHERE username='merchant'");
      management.apply(new AuthService.Actor("demo-new-shop", "campusshop", "校园烘焙社", "MERCHANT"),
          new ApplicationInput("校园烘焙社（演示）", "林店长", "00000000000", "bakery", "校园西门 · 演示地址"));
      var now = db.now();
      var date = now.toLocalDate();
      long minute = ChronoUnit.MINUTES.between(date.atStartOfDay(), now);
      long last = ChronoUnit.MINUTES.between(LocalTime.MIN, LocalTime.MAX);
      if (minute < last) {
        var startA = LocalTime.MIDNIGHT.plusMinutes(Math.max(0, minute - 50));
        var startB = LocalTime.MIDNIGHT.plusMinutes(Math.max(0, minute - 15));
        var endA = LocalTime.MIDNIGHT.plusMinutes(Math.min(last, minute + 80));
        var endB = LocalTime.MIDNIGHT.plusMinutes(Math.min(last, minute + 110));
        publish(db, "roll", 2, "麦穗 · 海盐卷", "bakery", "2 个 / 袋", 6, date, startA, endA);
        publish(db, "bun", 2, "麦穗 · 核桃包", "bakery", "1 个 / 袋", 8, date, startB, endB);
        publish(db, "fruit", 1, "麦穗 · 鲜果杯", "fruit", "1 杯", 5, date, startB, endB);
      }
      publish(db, "toast", 2, "麦穗 · 明早吐司", "bakery", "1 袋", 9,
          date.plusDays(1), LocalTime.of(9, 0), LocalTime.of(11, 0));
    };
  }

  private static void publish(Database db, String key, int store, String name, String category,
      String unit, int price, java.time.LocalDate date, LocalTime start, LocalTime end) {
    db.update("""
        INSERT INTO offers(id,store_id,category_id,name,description,unit,price,original_price,
                           stock,pickup_start,pickup_end,image,featured,surprise,status,created_at)
        VALUES(?,?,?,?,?,?,?,?,3,?,?,'',TRUE,FALSE,'active',?)
        """, "review-" + key, "demo-store-" + store, category, name,
        "门店自提 · 仅供演示", unit, price, price * 2,
        date.atTime(start), date.atTime(end), db.now());
  }
}
