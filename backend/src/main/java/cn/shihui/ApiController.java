package cn.shihui;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api")
class ApiController {
  private final AuthService auth;
  private final MarketplaceQuery query;
  private final ManagementService management;
  private final OrderService orders;
  private final EventHub hub;
  private final Database db;

  ApiController(
      AuthService auth,
      MarketplaceQuery query,
      ManagementService management,
      OrderService orders,
      EventHub hub,
      Database db) {
    this.auth = auth;
    this.query = query;
    this.management = management;
    this.orders = orders;
    this.hub = hub;
    this.db = db;
  }

  @GetMapping("/health")
  Map<String, Object> health() {
    db.count("SELECT 1");
    return Map.of("status", "ok", "database", "connected");
  }

  @GetMapping("/auth/csrf")
  Map<String, String> csrf(CsrfToken csrf) {
    return Map.of("token", csrf.getToken(), "headerName", csrf.getHeaderName());
  }

  @PostMapping("/auth/login")
  AuthService.Actor login(@Valid @RequestBody Credentials input, HttpServletRequest request) {
    return auth.login(input, request);
  }

  @PostMapping("/auth/register")
  AuthService.Actor register(@Valid @RequestBody Registration input, HttpServletRequest request) {
    return auth.register(input, request);
  }

  @PostMapping("/auth/admin-review")
  AuthService.Actor reviewLogin(@Valid @RequestBody ReviewLinkInput input, HttpServletRequest request) {
    return auth.enterReview(input, request);
  }

  @PutMapping("/auth/profile")
  @PreAuthorize("isAuthenticated()")
  Map<String, Boolean> profile(@Valid @RequestBody ProfileInput input, HttpServletRequest request) {
    auth.updateProfile(input, request);
    return Map.of("ok", true);
  }

  @PostMapping("/auth/logout")
  Map<String, Boolean> logout(HttpServletRequest request) {
    auth.logout(request);
    return Map.of("ok", true);
  }

  @GetMapping("/state")
  Map<String, Object> state(HttpServletRequest request) {
    AuthService.Actor actor = auth.current(request);
    Map<String, Object> state = query.state(actor);
    state.put("reviewSession", actor != null && request.getSession(false).getAttribute("reviewUntil") != null);
    return state;
  }

  @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  @PreAuthorize("isAuthenticated()")
  SseEmitter events(HttpServletRequest request, @RequestParam(defaultValue = "") String clientId) {
    AuthService.Actor user = auth.require(request);
    return hub.connect(
        user.id(), user.role(),
        request.getSession().getId(),
        clientId.isEmpty() ? java.util.UUID.randomUUID().toString() : clientId);
  }

  @PostMapping("/applications")
  @PreAuthorize("hasRole('MERCHANT')")
  Map<String, Boolean> apply(
      @Valid @RequestBody ApplicationInput input, HttpServletRequest request) {
    management.apply(auth.require(request), input);
    return Map.of("ok", true);
  }

  @PutMapping("/admin/applications/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  Map<String, Boolean> review(
      @PathVariable String id, @Valid @RequestBody ReviewInput input, HttpServletRequest request) {
    management.review(auth.admin(request), id, input);
    return Map.of("ok", true);
  }

  @PostMapping("/admin/categories")
  @PreAuthorize("hasRole('ADMIN')")
  Map<String, String> category(
      @Valid @RequestBody CategoryInput input, HttpServletRequest request) {
    auth.admin(request);
    return Map.of("id", management.category(null, input));
  }

  @PutMapping("/admin/categories/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  Map<String, String> categoryEdit(
      @PathVariable String id,
      @Valid @RequestBody CategoryInput input,
      HttpServletRequest request) {
    auth.admin(request);
    return Map.of("id", management.category(id, input));
  }

  @DeleteMapping("/admin/categories/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  Map<String, Boolean> categoryDelete(@PathVariable String id, HttpServletRequest request) {
    auth.admin(request);
    management.deleteCategory(id);
    return Map.of("ok", true);
  }

  @PostMapping("/seller/offers")
  @PreAuthorize("hasRole('MERCHANT')")
  Map<String, String> offer(@Valid @RequestBody OfferInput input, HttpServletRequest request) {
    return Map.of("id", management.saveOffer(auth.require(request), null, input));
  }

  @PutMapping("/seller/offers/{id}")
  @PreAuthorize("hasRole('MERCHANT')")
  Map<String, String> offerEdit(
      @PathVariable String id, @Valid @RequestBody OfferInput input, HttpServletRequest request) {
    return Map.of("id", management.saveOffer(auth.require(request), id, input));
  }

  @DeleteMapping("/seller/offers/{id}")
  @PreAuthorize("hasRole('MERCHANT')")
  Map<String, Boolean> offerDelete(@PathVariable String id, HttpServletRequest request) {
    management.deleteOffer(auth.require(request), id);
    return Map.of("ok", true);
  }

  @PutMapping("/favorites/{id}")
  @PreAuthorize("hasRole('CUSTOMER')")
  Map<String, Boolean> favorite(@PathVariable String id, HttpServletRequest request) {
    management.favorite(auth.require(request), id, true);
    return Map.of("ok", true);
  }

  @DeleteMapping("/favorites/expired")
  @PreAuthorize("hasRole('CUSTOMER')")
  Map<String, Boolean> clearExpiredFavorites(HttpServletRequest request) {
    management.clearExpiredFavorites(auth.require(request));
    return Map.of("ok", true);
  }

  @DeleteMapping("/favorites/{id}")
  @PreAuthorize("hasRole('CUSTOMER')")
  Map<String, Boolean> unfavorite(@PathVariable String id, HttpServletRequest request) {
    management.favorite(auth.require(request), id, false);
    return Map.of("ok", true);
  }

  @GetMapping("/orders/history")
  @PreAuthorize("hasAnyRole('CUSTOMER', 'MERCHANT')")
  MarketplaceQuery.OrderPage history(@RequestParam String before, HttpServletRequest request) {
    return query.orderPage(auth.require(request), before);
  }

  @GetMapping("/notifications")
  @PreAuthorize("isAuthenticated()")
  List<Map<String, Object>> notifications(@RequestParam long before, HttpServletRequest request) {
    return query.notifications(auth.require(request), before);
  }

  @PostMapping("/orders")
  @PreAuthorize("hasRole('CUSTOMER')")
  Map<String, String> createOrder(
      @Valid @RequestBody OrderInput input, HttpServletRequest request) {
    return Map.of("id", orders.create(auth.require(request), input));
  }

  @PostMapping("/orders/checkout")
  @PreAuthorize("hasRole('CUSTOMER')")
  Map<String, List<String>> checkout(
      @Valid @RequestBody OrderInput input, HttpServletRequest request) {
    return Map.of("ids", orders.checkout(auth.require(request), input));
  }

  @PutMapping("/orders/{id}/status")
  @PreAuthorize("hasAnyRole('CUSTOMER', 'MERCHANT')")
  Map<String, Boolean> status(
      @PathVariable String id, @Valid @RequestBody StatusInput input, HttpServletRequest request) {
    orders.transition(auth.require(request), id, input.status());
    return Map.of("ok", true);
  }

  @PostMapping("/orders/{id}/verify")
  @PreAuthorize("hasRole('MERCHANT')")
  Map<String, Boolean> verify(
      @PathVariable String id, @Valid @RequestBody VerifyInput input, HttpServletRequest request) {
    String error = orders.verify(auth.require(request), id, input.code());
    if (error != null) throw new ApiException(400, error);
    return Map.of("ok", true);
  }

  @PutMapping("/notifications/read")
  @PreAuthorize("isAuthenticated()")
  Map<String, Boolean> read(@RequestParam long through, HttpServletRequest request) {
    management.readNotifications(auth.require(request), through);
    return Map.of("ok", true);
  }
}
