package cn.shihui;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
  "app.refresh-demo-catalog=true",
  "app.admin-review-token=" + MarketplaceIntegrationTest.REVIEW_TOKEN,
  "app.admin-review-expires=1792670400"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MarketplaceIntegrationTest {
  static final String REVIEW_TOKEN = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
  @Autowired MockMvc mvc;
  @Autowired AuthService authForTests;
  @Autowired ObjectMapper json;
  @Autowired Database db;
  @Autowired DemoSeeder seeder;
  @Autowired DemoCatalog demoCatalog;
  @Autowired ManagementService management;
  @Autowired OrderService orders;
  @Autowired MarketplaceQuery query;
  @Autowired EventHub hub;
  @Autowired MutableClock clock;
  final AuthService.Actor customer =
      new AuthService.Actor("demo-customer", "customer", "顾客", "CUSTOMER");
  final AuthService.Actor merchant =
      new AuthService.Actor("demo-merchant-2", "merchant", "店长", "MERCHANT");

  @TestConfiguration
  static class TimeConfig {
    @Bean
    @Primary
    MutableClock testClock() {
      return new MutableClock();
    }
  }

  static class MutableClock extends Clock {
    Instant instant = Instant.parse("2026-10-22T11:15:00Z");

    public ZoneId getZone() {
      return ZoneId.of("Asia/Shanghai");
    }

    public Clock withZone(ZoneId zone) {
      return Clock.fixed(instant, zone);
    }

    public Instant instant() {
      return instant;
    }
  }

  @BeforeEach
  void reset() throws Exception {
    try (var connection = Objects.requireNonNull(db.jdbc.getDataSource()).getConnection()) {
      assertThat(connection.getCatalog()).isEqualToIgnoringCase("shihui_test");
    }
    clock.instant = Instant.parse("2026-10-22T11:15:00Z");
    Object target =
        org.springframework.test.util.AopTestUtils.getUltimateTargetObject(authForTests);
    ((Map<?, ?>) org.springframework.test.util.ReflectionTestUtils.getField(target, "attempts"))
        .clear();
    for (String table :
        List.of(
            "pickup_verifications",
            "order_lines",
            "pickup_orders",
            "favorites",
            "notifications",
            "offers",
            "application_reviews",
            "stores",
            "merchant_applications",
            "categories",
            "users")) db.update("DELETE FROM " + table);
    seeder.run();
  }

  @Test
  void demoCatalogPublishesAcrossDaysWithoutRestockingExistingBatches() {
    clock.instant = Instant.parse("2026-10-22T08:00:00Z");
    demoCatalog.refresh();
    var offers = db.rows(
        "SELECT id,pickup_start,pickup_end FROM offers WHERE id LIKE 'demo-day-%'");
    var today = db.now().toLocalDate();
    assertThat(offers).anySatisfy(offer -> {
      assertThat(Database.time(offer, "pickupStart").toLocalDate()).isEqualTo(today);
      assertThat(Database.time(offer, "pickupEnd").toLocalTime()).isEqualTo(LocalTime.of(19, 0));
    }).anySatisfy(offer -> {
      assertThat(Database.time(offer, "pickupStart").toLocalDate()).isEqualTo(today);
      assertThat(Database.time(offer, "pickupEnd").toLocalTime()).isAfter(LocalTime.of(21, 0));
    }).anySatisfy(offer -> {
      assertThat(Database.time(offer, "pickupStart")).isEqualTo(today.plusDays(1).atStartOfDay());
    });

    Object id = offers.get(0).get("id");
    db.update("UPDATE offers SET stock=0,status='hidden' WHERE id=?", id);
    demoCatalog.refresh();
    assertThat(db.count("SELECT COUNT(*) FROM offers WHERE id LIKE 'demo-day-%'"))
        .isEqualTo(offers.size());
    assertThat(db.count("SELECT COUNT(*) FROM offers WHERE id=? AND stock=0 AND status='hidden'", id))
        .isEqualTo(1);

    clock.instant = Instant.parse("2026-10-22T16:00:00Z");
    demoCatalog.refresh();
    assertThat(query.offers(null)).anySatisfy(offer -> {
      assertThat(Database.str(offer, "id")).startsWith(DemoCatalog.OFFER_PREFIX);
      assertThat(offer.get("pickupDate")).isEqualTo(today.plusDays(2).toString());
    });
    assertThat(query.offers(null)).noneSatisfy(offer ->
        assertThat(offer.get("pickupDate")).isEqualTo(today.toString()));
  }

  MockHttpSession login(String username) throws Exception {
    return (MockHttpSession)
        mvc.perform(
                post("/api/auth/login")
                    .with(csrf())
                    .contentType("application/json")
                    .content(
                        json.writeValueAsBytes(
                            Map.of("username", username, "password", "TestPass2026!"))))
            .andExpect(status().isOk())
            .andReturn()
            .getRequest()
            .getSession(false);
  }

  String order(String offerId, int quantity, String key) {
    return orders.create(
        customer, new OrderInput(List.of(new OrderLineInput(offerId, quantity)), key));
  }

  String order(String offerId) {
    return order(offerId, 1, UUID.randomUUID().toString());
  }

  OrderLineInput quoted(String offerId, int quantity) {
    var row = db.one("SELECT * FROM offers WHERE id=?", offerId);
    var start = Database.time(row, "pickupStart");
    var end = Database.time(row, "pickupEnd");
    return new OrderLineInput(offerId, quantity, (BigDecimal) row.get("price"),
        new ExpectedOffer(Database.str(row, "name"), Database.str(row, "unit"),
            start.toLocalDate().toString(), start.toLocalTime().toString(), end.toLocalTime().toString()));
  }

  OfferInput draft(String name, int stock) {
    return new OfferInput(
        name,
        "bakery",
        "当日制作，取回后尽快食用",
        "1 份",
        new BigDecimal("12.50"),
        new BigDecimal("25.00"),
        stock,
        "2026-10-22",
        "18:00",
        "22:00",
        "",
        "active",
        null);
  }

  JsonNode state(MockHttpSession session) throws Exception {
    return json.readTree(
        mvc.perform(get("/api/state").session(session))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString());
  }

  @Test
  void reviewLinkGrantsTemporaryAdminAccessWithoutAccountChanges() throws Exception {
    mvc.perform(post("/api/auth/admin-review").with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(Map.of("token", "f".repeat(64)))))
        .andExpect(status().isForbidden());
    MockHttpSession session = (MockHttpSession) mvc.perform(
            post("/api/auth/admin-review").with(csrf()).contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("token", REVIEW_TOKEN))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("ADMIN"))
        .andReturn().getRequest().getSession(false);
    assertThat(state(session).path("reviewSession").asBoolean()).isTrue();
    mvc.perform(put("/api/auth/profile").session(session).with(csrf()).contentType("application/json")
            .content("{\"username\":\"admin\",\"displayName\":\"评审演示\"}"))
        .andExpect(status().isForbidden());
    mvc.perform(post("/api/admin/categories").session(session).with(csrf()).contentType("application/json")
            .content("{\"name\":\"平台演示\",\"description\":\"演示分类\"}"))
        .andExpect(status().isOk());
    clock.instant = clock.instant.plusSeconds(7201);
    assertThat(state(session).path("user").isNull()).isTrue();
  }

  @Test
  void accountChangesRequireCurrentPasswordAndKeepUserId() throws Exception {
    MockHttpSession session = login("customer");
    String profile = """
        {"username":"updated_customer","displayName":"新用户名",
         "currentPassword":"%s","newPassword":"ChangedPass2026!"}
        """;
    mvc.perform(put("/api/auth/profile").session(session).with(csrf()).contentType("application/json")
            .content(profile.formatted("WrongPass2026!")))
        .andExpect(status().isBadRequest());
    mvc.perform(put("/api/auth/profile").session(session).with(csrf()).contentType("application/json")
            .content(profile.formatted("TestPass2026!")))
        .andExpect(status().isOk());
    assertThat(state(session).path("user").path("id").asText()).isEqualTo(customer.id());
    assertThat(state(session).path("user").path("displayName").asText()).isEqualTo("新用户名");
    mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json")
            .content("{\"username\":\"updated_customer\",\"password\":\"ChangedPass2026!\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(customer.id()));
  }

  @Test
  void avatarCanBeSavedKeptAndClearedWithoutChangingCredentials() throws Exception {
    MockHttpSession session = login("customer");
    var image = new ByteArrayOutputStream();
    ImageIO.write(new BufferedImage(160, 160, BufferedImage.TYPE_INT_RGB), "jpeg", image);
    String avatar = "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(image.toByteArray());
    Map<String, String> profile = new HashMap<>(Map.of("username", "customer", "displayName", "头像测试"));

    profile.put("avatar", "data:image/jpeg;base64,AA==");
    mvc.perform(put("/api/auth/profile").session(session).with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(profile)))
        .andExpect(status().isBadRequest());

    profile.put("avatar", avatar);
    mvc.perform(put("/api/auth/profile").session(session).with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(profile)))
        .andExpect(status().isOk());
    assertThat(state(session).path("user").path("avatar").asText()).isEqualTo(avatar);

    profile.remove("avatar");
    mvc.perform(put("/api/auth/profile").session(session).with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(profile)))
        .andExpect(status().isOk());
    assertThat(state(login("customer")).path("user").path("avatar").asText()).isEqualTo(avatar);

    profile.put("avatar", "");
    mvc.perform(put("/api/auth/profile").session(session).with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(profile)))
        .andExpect(status().isOk());
    assertThat(state(session).path("user").path("avatar").isNull()).isTrue();
  }

  @Test
  void protectedRoutesRejectAnonymousWrongRolesAndDeletedSessions() throws Exception {
    mvc.perform(get("/api/events")).andExpect(status().isUnauthorized());
    mvc.perform(post("/api/seller/offers").with(csrf())).andExpect(status().isUnauthorized());
    mvc.perform(put("/api/admin/applications/unknown").with(csrf()))
        .andExpect(status().isUnauthorized());
    MockHttpSession buyer = login("customer");
    MockHttpSession seller = login("merchant");
    MockHttpSession admin = login("admin");
    mvc.perform(post("/api/seller/offers").session(buyer).with(csrf()))
        .andExpect(status().isForbidden());
    mvc.perform(post("/api/orders").session(seller).with(csrf()))
        .andExpect(status().isForbidden());
    mvc.perform(put("/api/favorites/offer-bread-set").session(admin).with(csrf()))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/unlisted").session(admin)).andExpect(status().isForbidden());
    db.update("UPDATE users SET role='CUSTOMER' WHERE username='merchant'");
    mvc.perform(post("/api/seller/offers").session(seller).with(csrf()))
        .andExpect(status().isForbidden());
  }

  @Test
  void authenticationCsrfAndRoleBoundaries() throws Exception {
    mvc.perform(post("/api/auth/login").contentType("application/json").content("{}"))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/orders")
                .with(csrf())
                .contentType("application/json")
                .content(
                    json.writeValueAsBytes(
                        Map.of(
                            "lines",
                            List.of(Map.of("offerId", "offer-bread-set", "quantity", 1)),
                            "requestKey",
                            UUID.randomUUID().toString()))))
        .andExpect(status().isUnauthorized());
    MockHttpSession session = login("customer");
    mvc.perform(
            post("/api/admin/categories")
                .session(session)
                .with(csrf())
                .contentType("application/json")
                .content("{\"name\":\"测试\",\"description\":\"测试分类\"}"))
        .andExpect(status().isForbidden());
    mvc.perform(
            put("/api/seller/offers/offer-bread-set")
                .session(session)
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsBytes(draft("测试", 3))))
        .andExpect(status().isForbidden());
    assertThat(
            db.one("SELECT password_hash FROM users WHERE username='customer'")
                .get("passwordHash")
                .toString())
        .startsWith("$2a$")
        .doesNotContain("TestPass");
    assertThat(state(session).path("applications")).isEmpty();
    mvc.perform(post("/api/auth/logout").session(session).with(csrf())).andExpect(status().isOk());
    assertThat(session.isInvalid()).isTrue();
  }

  @Test
  void registrationNeverCreatesAdministratorsAndMerchantNeedsApproval() throws Exception {
    int admins = db.count("SELECT COUNT(*) FROM users WHERE role='ADMIN'");
    for (String role : List.of("ADMIN", "admin", "UNKNOWN")) {
      mvc.perform(
              post("/api/auth/register")
                  .with(csrf())
                  .contentType("application/json")
                  .content(
                      json.writeValueAsBytes(
                          Map.of(
                              "username",
                              "blocked_admin",
                              "password",
                              "NewPass2026!",
                              "displayName",
                              "未授权",
                              "role",
                              role))))
          .andExpect(status().isBadRequest());
    }
    assertThat(db.count("SELECT COUNT(*) FROM users WHERE role='ADMIN'")).isEqualTo(admins);
    assertThat(db.count("SELECT COUNT(*) FROM users WHERE username='blocked_admin'")).isZero();
    var registration =
        mvc.perform(
                post("/api/auth/register")
                    .with(csrf())
                    .contentType("application/json")
                    .content(
                        json.writeValueAsBytes(
                            Map.of(
                                "username",
                                "first_shop",
                                "password",
                                "NewPass2026!",
                                "displayName",
                                "新店主",
                                "role",
                                "MERCHANT"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("MERCHANT"))
            .andReturn();
    MockHttpSession session = (MockHttpSession) registration.getRequest().getSession(false);
    mvc.perform(
            post("/api/seller/offers")
                .session(session)
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsBytes(draft("未经审核的商品", 2))))
        .andExpect(status().isNotFound());
    assertThat(state(session).path("storeId").isNull()).isTrue();
    assertThat(db.count("SELECT COUNT(*) FROM offers WHERE name='未经审核的商品'")).isZero();
    mvc.perform(
            post("/api/auth/register")
                .with(csrf())
                .contentType("application/json")
                .content(
                    json.writeValueAsBytes(
                        Map.of(
                            "username",
                            "first_customer",
                            "password",
                            "NewPass2026!",
                            "displayName",
                            "新顾客",
                            "role",
                            "CUSTOMER"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("CUSTOMER"));
  }

  @Test
  void selectedLoginRoleMustMatchStoredIdentity() throws Exception {
    var denied =
        mvc.perform(
                post("/api/auth/login")
                    .with(csrf())
                    .contentType("application/json")
                    .content(
                        json.writeValueAsBytes(
                            Map.of(
                                "username",
                                "customer",
                                "password",
                                "TestPass2026!",
                                "role",
                                "ADMIN"))))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ROLE_MISMATCH"))
            .andReturn();
    var deniedSession = denied.getRequest().getSession(false);
    assertThat(deniedSession == null ? null : deniedSession.getAttribute("userId")).isNull();
    for (var identity :
        Map.of("customer", "CUSTOMER", "merchant", "MERCHANT", "admin", "ADMIN").entrySet()) {
      mvc.perform(
              post("/api/auth/login")
                  .with(csrf())
                  .contentType("application/json")
                  .content(
                      json.writeValueAsBytes(
                          Map.of(
                              "username",
                              identity.getKey(),
                              "password",
                              "TestPass2026!",
                              "role",
                              identity.getValue()))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.role").value(identity.getValue()));
    }
  }

  @Test
  void customerCannotApplyAsMerchantAndMerchantCannotPlaceCustomerOrders() throws Exception {
    MockHttpSession buyer = login("customer"), seller = login("merchant");
    mvc.perform(
            post("/api/applications")
                .session(buyer)
                .with(csrf())
                .contentType("application/json")
                .content(
                    json.writeValueAsBytes(
                        new ApplicationInput("不匹配店铺", "顾客", "13800000000", "bakery", "测试地址"))))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/orders")
                .session(seller)
                .with(csrf())
                .contentType("application/json")
                .content(
                    json.writeValueAsBytes(
                        new OrderInput(
                            List.of(new OrderLineInput("offer-bread-set", 1)),
                            UUID.randomUUID().toString()))))
        .andExpect(status().isForbidden());
    mvc.perform(put("/api/favorites/offer-bread-set").session(seller).with(csrf()))
        .andExpect(status().isForbidden());
  }

  @Test
  void administratorBootstrapIsIdempotentAndDoesNotElevateExistingUsers() {
    var passwords = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder();
    AdminBootstrap bootstrap =
        new AdminBootstrap(db, passwords, "platform_owner", "OwnerPass2026!", "平台所有者");
    bootstrap.run();
    assertThat(db.count("SELECT COUNT(*) FROM users WHERE role='ADMIN'")).isEqualTo(1);
    db.update("DELETE FROM users WHERE role='ADMIN'");
    bootstrap.run();
    bootstrap.run();
    assertThat(db.count("SELECT COUNT(*) FROM users WHERE role='ADMIN'")).isEqualTo(1);
    assertThat(db.one("SELECT username FROM users WHERE role='ADMIN'").get("username"))
        .isEqualTo("platform_owner");
    db.update("DELETE FROM users WHERE role='ADMIN'");
    assertThatThrownBy(
            () -> new AdminBootstrap(db, passwords, "customer", "OwnerPass2026!", "平台所有者").run())
        .isInstanceOf(IllegalStateException.class);
    assertThat(db.one("SELECT role FROM users WHERE username='customer'").get("role"))
        .isEqualTo("CUSTOMER");
  }

  @Test
  void categoriesCrudChangesDatabaseAndGuardsReferences() throws Exception {
    MockHttpSession admin = login("admin");
    String response =
        mvc.perform(
                post("/api/admin/categories")
                    .session(admin)
                    .with(csrf())
                    .contentType("application/json")
                    .content("{\"name\":\"谷物主食\",\"description\":\"日常主食\"}"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    String id = json.readTree(response).get("id").asText();
    assertThat(db.count("SELECT COUNT(*) FROM categories WHERE id=?", id)).isEqualTo(1);
    mvc.perform(
            put("/api/admin/categories/" + id)
                .session(admin)
                .with(csrf())
                .contentType("application/json")
                .content("{\"name\":\"谷物杂粮\",\"description\":\"新说明\"}"))
        .andExpect(status().isOk());
    assertThat(db.one("SELECT name FROM categories WHERE id=?", id).get("name")).isEqualTo("谷物杂粮");
    mvc.perform(delete("/api/admin/categories/" + id).session(admin).with(csrf()))
        .andExpect(status().isOk());
    assertThat(db.count("SELECT COUNT(*) FROM categories WHERE id=?", id)).isZero();
    mvc.perform(delete("/api/admin/categories/bakery").session(admin).with(csrf()))
        .andExpect(status().isConflict());
  }

  @Test
  void admissionRevisionApprovalAndOwnership() throws Exception {
    String name = "newshop";
    MockHttpSession applicant =
        (MockHttpSession)
            mvc.perform(
                    post("/api/auth/register")
                        .with(csrf())
                        .contentType("application/json")
                        .content(
                            json.writeValueAsBytes(
                                Map.of(
                                    "username",
                                    name,
                                    "password",
                                    "NewPass2026!",
                                    "displayName",
                                    "小店长",
                                    "role",
                                    "MERCHANT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MERCHANT"))
                .andReturn()
                .getRequest()
                .getSession(false);
    ApplicationInput input =
        new ApplicationInput("社区面包房", "王店长", "13800000001", "bakery", "文三路 18 号");
    mvc.perform(
            post("/api/applications")
                .session(applicant)
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsBytes(input)))
        .andExpect(status().isOk());
    String id = state(applicant).path("application").path("id").asText();
    MockHttpSession admin = login("admin");
    mvc.perform(
            put("/api/admin/applications/" + id)
                .session(admin)
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsBytes(new ReviewInput(1, "revision", "补充门牌号"))))
        .andExpect(status().isOk());
    assertThat(state(applicant).path("notifications").toString()).contains("补充门牌号");
    mvc.perform(
            post("/api/applications")
                .session(applicant)
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsBytes(input)))
        .andExpect(status().isOk());
    assertThat(state(applicant).path("application").path("revision").asInt()).isEqualTo(2);
    mvc.perform(put("/api/admin/applications/" + id).session(admin).with(csrf())
            .contentType("application/json")
            .content(json.writeValueAsBytes(new ReviewInput(1, "approved", "旧审核"))))
        .andExpect(status().isConflict());
    mvc.perform(
            put("/api/admin/applications/" + id)
                .session(admin)
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsBytes(new ReviewInput(2, "approved", "审核通过"))))
        .andExpect(status().isOk());
    assertThat(state(applicant).path("user").path("role").asText()).isEqualTo("MERCHANT");
    assertThat(db.count("SELECT COUNT(*) FROM application_reviews WHERE application_id=?", id))
        .isEqualTo(2);
    assertThat(
            db.count(
                "SELECT COUNT(*) FROM stores WHERE owner_id=(SELECT user_id FROM"
                    + " merchant_applications WHERE id=?)",
                id))
        .isEqualTo(1);
    mvc.perform(delete("/api/seller/offers/offer-bread-set").session(applicant).with(csrf()))
        .andExpect(status().isNotFound());
  }

  @Test
  void inventoryIdempotencyCancellationAndNotifications() {
    int before = db.count("SELECT stock FROM offers WHERE id='offer-bread-set'");
    String key = UUID.randomUUID().toString(), id = order("offer-bread-set", 1, key);
    assertThat(order("offer-bread-set", 1, key)).isEqualTo(id);
    assertThat(db.count("SELECT stock FROM offers WHERE id='offer-bread-set'"))
        .isEqualTo(before - 1);
    assertThat(db.count("SELECT COUNT(*) FROM notifications WHERE user_id=?", merchant.id()))
        .isEqualTo(1);
    assertThat(query.orderPage(merchant, null).orders().get(0).get("code")).isEqualTo("");
    orders.transition(customer, id, "cancelled");
    assertThat(db.count("SELECT stock FROM offers WHERE id='offer-bread-set'")).isEqualTo(before);
    assertThatThrownBy(() -> orders.transition(customer, id, "cancelled"))
        .isInstanceOf(ApiException.class);
    assertThat(db.count("SELECT stock FROM offers WHERE id='offer-bread-set'")).isEqualTo(before);
  }

  @Test
  void noOversellingWithConcurrentCustomers() throws Exception {
    db.update("UPDATE offers SET stock=1 WHERE id='offer-bread-set'");
    db.update(
        "INSERT INTO users(id,username,password_hash,display_name,role)"
            + " VALUES('second','second','unused','另一顾客','CUSTOMER')");
    AuthService.Actor other = new AuthService.Actor("second", "second", "另一顾客", "CUSTOMER");
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch ready = new CountDownLatch(2), start = new CountDownLatch(1);
    try {
      List<Future<Boolean>> futures = new ArrayList<>();
      for (AuthService.Actor actor : List.of(customer, other))
        futures.add(
            pool.submit(
                () -> {
                  ready.countDown();
                  start.await();
                  try {
                    orders.create(
                        actor,
                        new OrderInput(
                            List.of(new OrderLineInput("offer-bread-set", 1)),
                            UUID.randomUUID().toString()));
                    return true;
                  } catch (ApiException e) {
                    assertThat(e.status).isEqualTo(409);
                    return false;
                  }
                }));
      assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
      start.countDown();
      int successes = 0;
      for (Future<Boolean> future : futures) if (future.get(10, TimeUnit.SECONDS)) successes++;
      assertThat(successes).isEqualTo(1);
      assertThat(db.count("SELECT stock FROM offers WHERE id='offer-bread-set'")).isZero();
      assertThat(db.count("SELECT COUNT(*) FROM pickup_orders")).isEqualTo(1);
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void atomicRollbackWhenOneItemHasNoStock() {
    int before = db.count("SELECT stock FROM offers WHERE id='offer-carrots'");
    db.update("UPDATE offers SET stock=0 WHERE id='offer-tomatoes'");
    assertThatThrownBy(
            () ->
                orders.create(
                    customer,
                    new OrderInput(
                        List.of(
                            new OrderLineInput("offer-carrots", 1),
                            new OrderLineInput("offer-tomatoes", 1)),
                        UUID.randomUUID().toString())))
        .isInstanceOf(ApiException.class);
    assertThat(db.count("SELECT stock FROM offers WHERE id='offer-carrots'")).isEqualTo(before);
    assertThat(db.count("SELECT COUNT(*) FROM pickup_orders")).isZero();
  }

  @Test
  void snapshotsSoftDeletionAndPhysicalDeletion() {
    String unused = management.saveOffer(merchant, null, draft("可删除商品", 2));
    management.deleteOffer(merchant, unused);
    assertThat(db.count("SELECT COUNT(*) FROM offers WHERE id=?", unused)).isZero();
    String id = order("offer-bread-set");
    db.update("UPDATE offers SET name='修改后的名称',price=20.00 WHERE id='offer-bread-set'");
    assertThat(db.one("SELECT name,price FROM order_lines WHERE order_id=?", id).get("name"))
        .isEqualTo("今日烘焙小满袋");
    management.deleteOffer(merchant, "offer-bread-set");
    assertThat(db.one("SELECT status FROM offers WHERE id='offer-bread-set'").get("status"))
        .isEqualTo("hidden");
    orders.transition(customer, id, "cancelled");
    assertThat(db.count("SELECT stock FROM offers WHERE id='offer-bread-set'")).isEqualTo(3);
  }

  @Test
  void visibleOrdersKeepTheirOwnLineItems() {
    String bread = order("offer-bread-set");
    String carrots = order("offer-carrots", 2, UUID.randomUUID().toString());
    assertThat(query.orderPage(customer, null).orders())
        .hasSize(2)
        .anySatisfy(row -> {
          assertThat(row).containsEntry("id", bread);
          assertThat(row.get("lines")).isEqualTo(db.rows(
              "SELECT offer_id,category_id,name,unit,price,quantity,image FROM order_lines WHERE order_id=?",
              bread));
        })
        .anySatisfy(row -> {
          assertThat(row).containsEntry("id", carrots);
          assertThat(row.get("lines")).isEqualTo(db.rows(
              "SELECT offer_id,category_id,name,unit,price,quantity,image FROM order_lines WHERE order_id=?",
              carrots));
        });
    assertThat(query.orderPage(merchant, null).orders()).extracting(row -> row.get("id")).containsExactly(bread);
  }

  @Test
  void pickupCodeOwnershipAttemptsAndExactlyOnce() {
    String id = order("offer-bread-set");
    orders.transition(merchant, id, "ready");
    String code =
        Database.str(db.one("SELECT pickup_code FROM pickup_orders WHERE id=?", id), "pickupCode");
    assertThat(query.orderPage(customer, null).orders().get(0).get("code")).isEqualTo(code);
    assertThat(query.orderPage(merchant, null).orders().get(0).get("code")).isEqualTo("");
    assertThatThrownBy(() -> orders.verify(customer, id, code)).isInstanceOf(ApiException.class);
    String wrong = code.equals("000000") ? "000001" : "000000";
    for (int i = 0; i < 5; i++) assertThat(orders.verify(merchant, id, wrong)).isNotNull();
    assertThat(orders.verify(merchant, id, code)).contains("5 分钟");
    clock.instant = clock.instant.plusSeconds(301);
    assertThat(orders.verify(merchant, id, code)).isNull();
    assertThatThrownBy(() -> orders.verify(merchant, id, code)).isInstanceOf(ApiException.class);
    assertThat(db.count("SELECT COUNT(*) FROM pickup_verifications WHERE order_id=?", id))
        .isEqualTo(1);
  }

  @Test
  void checkoutRejectsChangedPricesBeforeWritingAndCanRetry() throws Exception {
    MockHttpSession session = login("customer");
    String key = UUID.randomUUID().toString();
    int stock = db.count("SELECT stock FROM offers WHERE id='offer-bread-set'");
    BigDecimal current = (BigDecimal) db.one(
        "SELECT price FROM offers WHERE id='offer-bread-set'").get("price");
    String path = "/api/orders/checkout";
    ExpectedOffer expected = quoted("offer-bread-set", 1).expectedOffer();
    mvc.perform(post(path).session(session).with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(new OrderInput(
                List.of(new OrderLineInput("offer-bread-set", 1, current.add(BigDecimal.ONE), expected)), key))))
        .andExpect(status().isConflict());
    assertThat(db.count("SELECT COUNT(*) FROM pickup_orders")).isZero();
    assertThat(db.count("SELECT stock FROM offers WHERE id='offer-bread-set'")).isEqualTo(stock);
    mvc.perform(post(path).session(session).with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(new OrderInput(
                List.of(new OrderLineInput("offer-bread-set", 1, current, expected)), key))))
        .andExpect(status().isOk());
    assertThat(db.count("SELECT stock FROM offers WHERE id='offer-bread-set'")).isEqualTo(stock - 1);
  }

  @Test
  void checkoutRejectsAnEmptyLine() throws Exception {
    mvc.perform(post("/api/orders/checkout").session(login("customer")).with(csrf())
            .contentType("application/json")
            .content("{\"lines\":[null],\"requestKey\":\"validation-case-1234\"}"))
        .andExpect(status().isBadRequest());
    assertThat(db.count("SELECT COUNT(*) FROM pickup_orders")).isZero();
  }

  @Test
  void checkoutSplitsByStoreAndPickupWindowAndCanBeRetried() throws Exception {
    db.update("UPDATE offers SET pickup_start=?,pickup_end=? WHERE id='offer-milk'",
        LocalDateTime.parse("2026-10-23T18:00"), LocalDateTime.parse("2026-10-23T23:00"));
    db.update("UPDATE offers SET store_id=? WHERE id='offer-milk'", "demo-store-3");
    List<OrderLineInput> lines = List.of(
        quoted("offer-bread-set", 1),
        quoted("offer-carrots", 1),
        quoted("offer-tomatoes", 2),
        quoted("offer-milk", 1));
    OrderInput input = new OrderInput(lines, UUID.randomUUID().toString());
    MockHttpSession buyer = login("customer");
    String path = "/api/orders/checkout";
    byte[] payload = json.writeValueAsBytes(input);
    String first = mvc.perform(post(path).session(buyer).with(csrf())
            .contentType("application/json").content(payload))
        .andExpect(status().isOk()).andExpect(jsonPath("$.ids.length()").value(3))
        .andReturn().getResponse().getContentAsString();
    mvc.perform(post(path).session(buyer).with(csrf())
            .contentType("application/json").content(payload))
        .andExpect(status().isOk()).andExpect(content().json(first));
    assertThat(db.count("SELECT COUNT(*) FROM pickup_orders")).isEqualTo(3);
    assertThat(db.count("SELECT COUNT(*) FROM order_lines")).isEqualTo(4);
    assertThat(db.count("SELECT stock FROM offers WHERE id='offer-tomatoes'")).isEqualTo(5);
    assertThat(query.orderPage(merchant, null).orders()).hasSize(1);
    assertThat(db.count("SELECT COUNT(*) FROM notifications WHERE user_id=?",
        "demo-merchant-3")).isEqualTo(2);
  }

  @Test
  void checkoutKeepsAllInventoryWhenAnItemAtAnotherStoreIsUnavailable() {
    db.update("UPDATE offers SET stock=0 WHERE id='offer-tomatoes'");
    OrderInput input = new OrderInput(
        List.of(quoted("offer-bread-set", 1), quoted("offer-tomatoes", 1)),
        UUID.randomUUID().toString());
    assertThatThrownBy(() -> orders.checkout(customer, input)).isInstanceOf(ApiException.class);
    assertThat(db.count("SELECT stock FROM offers WHERE id='offer-bread-set'")).isEqualTo(3);
    assertThat(db.count("SELECT COUNT(*) FROM pickup_orders")).isZero();
    assertThat(db.count("SELECT COUNT(*) FROM notifications")).isZero();
  }

  @Test
  void expiryRestoresOnlyStockThatCanStillBeSold() {
    db.update(
        "UPDATE offers SET pickup_end=? WHERE id='offer-carrots'",
        LocalDateTime.parse("2026-10-22T21:00:00"));
    int carrots = db.count("SELECT stock FROM offers WHERE id='offer-carrots'");
    int tomatoes = db.count("SELECT stock FROM offers WHERE id='offer-tomatoes'");
    OrderInput reservation = new OrderInput(
        List.of(new OrderLineInput("offer-carrots", 1), new OrderLineInput("offer-tomatoes", 1)),
        UUID.randomUUID().toString());
    String id = orders.create(customer, reservation);
    assertThat(db.count("SELECT stock FROM offers WHERE id='offer-carrots'")).isEqualTo(carrots - 1);

    clock.instant = clock.instant.plusSeconds(3600);
    orders.expire();
    orders.expire();

    assertThat(db.one("SELECT status FROM pickup_orders WHERE id=?", id).get("status"))
        .isEqualTo("expired");
    assertThat(db.count("SELECT stock FROM offers WHERE id='offer-carrots'")).isEqualTo(carrots);
    assertThat(db.count("SELECT stock FROM offers WHERE id='offer-tomatoes'")).isEqualTo(tomatoes - 1);
  }

  @Test
  void expiredOrdersDoNotRestoreExpiredStock() {
    String id = order("offer-bread-set");
    assertThatThrownBy(() -> orders.transition(merchant, id, "expired"))
        .isInstanceOf(ApiException.class);
    clock.instant = clock.instant.plusSeconds(7200);
    orders.expire();
    assertThat(db.one("SELECT status FROM pickup_orders WHERE id=?", id).get("status"))
        .isEqualTo("expired");
    assertThat(db.count("SELECT stock FROM offers WHERE id='offer-bread-set'")).isEqualTo(2);
    assertThatThrownBy(() -> order("offer-bread-set")).isInstanceOf(ApiException.class);
  }

  @Test
  void optimisticVersionRejectsStaleStockEdits() {
    order("offer-bread-set");
    OfferInput stale =
        new OfferInput(
            "编辑商品",
            "bakery",
            "说明",
            "1 份",
            new BigDecimal("15.90"),
            new BigDecimal("36.00"),
            3,
            "2026-10-22",
            "19:00",
            "20:30",
            "",
            "active",
            0L);
    assertThatThrownBy(() -> management.saveOffer(merchant, "offer-bread-set", stale))
        .isInstanceOf(ApiException.class)
        .hasMessageContaining("已变化");
    assertThat(db.count("SELECT stock FROM offers WHERE id='offer-bread-set'")).isEqualTo(2);
  }

  @Test
  void invalidCalendarDatesReturnValidationErrorAndDoNotWrite() throws Exception {
    MockHttpSession seller = login("merchant");
    int count = db.count("SELECT COUNT(*) FROM offers");
    var input = json.valueToTree(draft("日期校验", 2));
    ((com.fasterxml.jackson.databind.node.ObjectNode) input).put("pickupDate", "2026-02-30");
    mvc.perform(
            post("/api/seller/offers")
                .session(seller)
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsBytes(input)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    ((com.fasterxml.jackson.databind.node.ObjectNode) input)
        .put("pickupDate", "2026-10-22")
        .put("pickupEnd", "25:00");
    mvc.perform(
            post("/api/seller/offers")
                .session(seller)
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsBytes(input)))
        .andExpect(status().isBadRequest());
    assertThat(db.count("SELECT COUNT(*) FROM offers")).isEqualTo(count);
  }

  @Test
  void eventReconnectReplacesOldStreamAndReturnsJsonErrors() throws Exception {
    mvc.perform(get("/api/events").accept("text/event-stream"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith("application/json"));
    MockHttpSession session = login("customer");
    try {
      mvc.perform(
              get("/api/events")
                  .session(session)
                  .param("clientId", "bad")
                  .accept("text/event-stream"))
          .andExpect(status().isBadRequest())
          .andExpect(content().contentTypeCompatibleWith("application/json"));
      var previous =
          mvc.perform(
                  get("/api/events")
                      .session(session)
                      .param("clientId", "browser-tab-1")
                      .accept("text/event-stream"))
              .andExpect(status().isOk())
              .andExpect(request().asyncStarted())
              .andReturn();
      for (int i = 0; i < 8; i++) {
        var current =
            mvc.perform(
                    get("/api/events")
                        .session(session)
                        .param("clientId", "browser-tab-1")
                        .accept("text/event-stream"))
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted())
                .andReturn();
        mvc.perform(asyncDispatch(previous)).andExpect(status().isOk());
        previous = current;
      }
      for (int i = 2; i <= 5; i++) {
        mvc.perform(
                get("/api/events")
                    .session(session)
                    .param("clientId", "browser-tab-" + i)
                    .accept("text/event-stream"))
            .andExpect(status().isOk())
            .andExpect(request().asyncStarted());
      }
      mvc.perform(
              get("/api/events")
                  .session(session)
                  .param("clientId", "browser-tab-6")
                  .accept("text/event-stream"))
          .andExpect(status().isTooManyRequests())
          .andExpect(content().contentTypeCompatibleWith("application/json"))
          .andExpect(jsonPath("$.message").value("打开的页面过多，请关闭部分页面后重试"));
    } finally {
      hub.disconnect(session.getId());
    }
  }

  @Test
  void checkoutRequiresTermsAndRejectsChangesWithoutReserving() throws Exception {
    var buyer = login("customer");
    String path = "/api/orders/checkout";
    String key = UUID.randomUUID().toString();
    var line = quoted("offer-bread-set", 1);
    assertThat(line.expectedOffer().pickupStart()).isEqualTo("19:00");
    assertThat(line.expectedOffer().pickupEnd()).isEqualTo("20:30");
    var unquoted = new OrderInput(List.of(new OrderLineInput(line.offerId(), 1)), key);
    mvc.perform(post(path).session(buyer).with(csrf()).contentType("application/json")
        .content(json.writeValueAsBytes(unquoted))).andExpect(status().isBadRequest());
    var request = new OrderInput(List.of(line), key);
    db.update("UPDATE offers SET pickup_start=? WHERE id=?", db.now().plusMinutes(10), line.offerId());
    mvc.perform(post(path).session(buyer).with(csrf()).contentType("application/json")
        .content(json.writeValueAsBytes(request))).andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("TERMS_CHANGED"));
    assertThat(db.count("SELECT COUNT(*) FROM pickup_orders")).isZero();
    assertThat(db.count("SELECT stock FROM offers WHERE id=?", line.offerId())).isEqualTo(3);
    assertThat(db.count("SELECT COUNT(*) FROM notifications")).isZero();
  }

  @Test
  void retryMustMatchContentsButCanReorderItems() {
    String key = UUID.randomUUID().toString();
    var bread = quoted("offer-bread-set", 1);
    var carrots = quoted("offer-carrots", 1);
    var first = orders.checkout(customer, new OrderInput(List.of(bread, carrots), key));
    assertThat(orders.checkout(customer, new OrderInput(List.of(carrots, bread), key))).isEqualTo(first);
    var changed = new OrderInput(List.of(quoted("offer-bread-set", 2), carrots), key);
    assertThatThrownBy(() -> orders.checkout(customer, changed))
        .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code).isEqualTo("REQUEST_CONFLICT"));
    assertThat(db.count("SELECT stock FROM offers WHERE id=?", bread.offerId())).isEqualTo(2);
  }

  @Test
  void failureAfterFirstStoreRollsBackStockLinesAndNotifications() {
    var bread = quoted("offer-bread-set", 1);
    var apple = quoted("offer-apple-box", 1);
    db.update("DELETE FROM merchant_applications WHERE user_id='demo-merchant-1'");
    var input = new OrderInput(List.of(bread, apple), UUID.randomUUID().toString());
    assertThatThrownBy(() -> orders.checkout(customer, input)).isInstanceOf(ApiException.class);
    assertThat(db.count("SELECT stock FROM offers WHERE id=?", bread.offerId())).isEqualTo(3);
    for (String table : List.of("pickup_orders", "order_lines", "notifications"))
      assertThat(db.count("SELECT COUNT(*) FROM " + table)).isZero();
  }

  @Test
  void countsAndReadWatermarkAreIndependentOfTheNotificationPage() throws Exception {
    var session = login("customer");
    for (int i = 0; i < 101; i++) management.notifyUser(customer.id(), "消息", "通知" + i, "/orders");
    var snapshot = state(session);
    assertThat(snapshot.path("unreadTotal").asInt()).isEqualTo(101);
    var notifications = snapshot.path("notifications");
    assertThat(notifications).hasSize(100);
    mvc.perform(get("/api/notifications").session(session)
        .param("before", notifications.get(99).path("sequenceNo").asText()))
        .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    management.notifyUser(customer.id(), "更新", "刚到达", "/orders");
    mvc.perform(put("/api/notifications/read").session(session).with(csrf())
        .param("through", notifications.get(0).path("sequenceNo").asText())).andExpect(status().isOk());
    assertThat(state(session).path("unreadTotal").asInt()).isEqualTo(1);
  }

  @Test
  void expiryDrainsMoreThanOneBatchAndOnlyClosedOrdersArePaged() throws Exception {
    String first = order("offer-bread-set");
    for (int i = 1; i < 101; i++) {
      db.update("""
          INSERT INTO pickup_orders(id,user_id,store_id,store_name,address,pickup_start,pickup_end,
              created_at,status,pickup_code,request_key)
          SELECT ?,user_id,store_id,store_name,address,pickup_start,pickup_end,
              created_at,status,pickup_code,? FROM pickup_orders WHERE id=?
          """, db.id(), db.id(), first);
    }
    JsonNode admin = state(login("admin"));
    assertThat(admin.path("orders")).isEmpty();
    assertThat(admin.path("offers")).isEmpty();
    assertThat(admin.path("dashboard").path("pending").asInt()).isEqualTo(101);
    assertThat(admin.path("categories").get(0).path("applicationCount").asInt()).isPositive();
    var buyer = login("customer");
    var active = state(buyer);
    assertThat(active.path("orders")).hasSize(101);
    assertThat(active.path("orders").get(0).has("checkoutKey")).isFalse();
    clock.instant = clock.instant.plusSeconds(7200);
    orders.expire();
    assertThat(db.count("SELECT COUNT(*) FROM pickup_orders WHERE status='expired'")).isEqualTo(101);
    var closed = state(buyer);
    assertThat(closed.path("orders")).hasSize(30);
    assertThat(closed.path("orderCounts").path("expired").asInt()).isEqualTo(101);
    var page = mvc.perform(get("/api/orders/history").session(buyer)
        .param("before", closed.path("historyCursor").asText())).andExpect(status().isOk())
        .andExpect(jsonPath("$.orders.length()").value(30)).andReturn();
    var second = json.readTree(page.getResponse().getContentAsString());
    Set<String> ids = new HashSet<>();
    for (var group : List.of(closed, second))
      group.path("orders").forEach(item -> assertThat(ids.add(item.path("id").asText())).isTrue());
  }

  @Test
  void clearingExpiredFavoritesKeepsCurrentAndOtherCustomersFavorites() throws Exception {
    var session = login("customer");
    var id = state(session).path("user").path("id").asText();
    mvc.perform(put("/api/favorites/offer-bread-set").session(session).with(csrf()))
        .andExpect(status().isOk());
    String other = Database.str(db.one("SELECT id FROM offers WHERE id<>'offer-bread-set' LIMIT 1"), "id");
    db.update("INSERT INTO favorites(user_id,offer_id) VALUES(?,?)", id, other);
    db.update("UPDATE offers SET pickup_start=?,pickup_end=? WHERE id=?",
        db.now().minusHours(2), db.now().minusHours(1), other);
    db.update("INSERT INTO favorites(user_id,offer_id) SELECT id,? FROM users WHERE id<>? LIMIT 1", other, id);
    assertThat(state(session).path("archivedFavorites").get(0).path("id").asText()).isEqualTo(other);
    mvc.perform(delete("/api/favorites/expired").session(session).with(csrf()))
        .andExpect(status().isOk());
    assertThat(state(session).path("favorites").get(0).asText()).isEqualTo("offer-bread-set");
    assertThat(state(session).path("archivedFavorites")).isEmpty();
    assertThat(db.count("SELECT COUNT(*) FROM favorites WHERE offer_id=?", other)).isEqualTo(1);
  }

  private OfferInput changedProduct(String name, String category, String unit, String end, long version) {
    return new OfferInput(name, category, "限时自提", unit, new BigDecimal("13.00"),
        new BigDecimal("36.00"), 7, "2026-10-22", "19:00", end, "", "active", version);
  }

  @Test
  void pendingAndReadyOrdersKeepStockInTheirOriginalBatch() {
    String product = "offer-bread-set";
    String id = order(product);
    for (String status : List.of("pending", "ready")) {
      if (status.equals("ready")) orders.transition(merchant, id, "ready");
      for (OfferInput edit : List.of(
          changedProduct("抹茶蛋糕", "bakery", "3 件 / 袋", "20:30", 1L),
          changedProduct("今日烘焙小满袋", "fruit", "3 件 / 袋", "20:30", 1L),
          changedProduct("今日烘焙小满袋", "bakery", "1 件 / 袋", "20:30", 1L),
          changedProduct("今日烘焙小满袋", "bakery", "3 件 / 袋", "20:31", 1L))) {
        assertThatThrownBy(() -> management.saveOffer(merchant, product, edit))
            .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.status).isEqualTo(409));
        assertThat(db.count("SELECT stock FROM offers WHERE id=?", product)).isEqualTo(2);
      }
    }
    orders.transition(customer, id, "cancelled");
    assertThat(db.count("SELECT stock FROM offers WHERE id=?", product)).isEqualTo(3);
    management.saveOffer(merchant, product, changedProduct("抹茶蛋糕", "dessert", "1 件", "20:30", 2L));
    assertThat(db.count("SELECT stock FROM offers WHERE id=?", product)).isEqualTo(7);
  }

  @Test
  void saleTermsCanChangeWithoutRepricingExistingOrders() {
    String id = order("offer-bread-set");
    management.saveOffer(merchant, "offer-bread-set",
        changedProduct("今日烘焙小满袋", "bakery", "3 件 / 袋", "20:30", 1L));
    assertThat((BigDecimal) db.one("SELECT price FROM order_lines WHERE order_id=?", id).get("price"))
        .isEqualByComparingTo("15.90");
    assertThat((BigDecimal) db.one("SELECT price FROM offers WHERE id='offer-bread-set'").get("price"))
        .isEqualByComparingTo("13.00");
    orders.transition(merchant, id, "rejected");
    assertThat(db.count("SELECT stock FROM offers WHERE id='offer-bread-set'")).isEqualTo(8);
  }

  @Test
  void checkoutUsesCommonWindowAndSeparatesTouchingEndpoints() {
    db.update("UPDATE offers SET store_id='demo-store-2' WHERE id IN ('offer-apple-box','offer-milk')");
    db.update("UPDATE offers SET pickup_start=? WHERE id='offer-milk'", LocalDateTime.parse("2026-10-22T20:30"));
    var input = new OrderInput(List.of(quoted("offer-apple-box", 1), quoted("offer-bread-set", 1),
        quoted("offer-milk", 1)), UUID.randomUUID().toString());
    assertThat(orders.checkout(customer, input)).hasSize(2);
    var times = db.rows("SELECT pickup_start,pickup_end FROM pickup_orders ORDER BY pickup_start");
    assertThat(Database.time(times.get(0), "pickupStart")).isEqualTo("2026-10-22T19:00:00");
    assertThat(Database.time(times.get(0), "pickupEnd")).isEqualTo("2026-10-22T20:30:00");
    assertThat(Database.time(times.get(1), "pickupStart")).isEqualTo("2026-10-22T20:30:00");
    assertThat(orders.checkout(customer, input)).hasSize(2);
    assertThat(db.count("SELECT COUNT(*) FROM order_lines")).isEqualTo(3);
  }
}
