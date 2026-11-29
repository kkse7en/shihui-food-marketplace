package cn.shihui;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AuthService {
  record Actor(String id, String username, String displayName, String role) {}

  private final Database db;
  private final PasswordEncoder passwords;
  private final EventHub hub;
  private final Map<String, List<Long>> attempts = new LinkedHashMap<>(128, 0.75f, true);
  private final String dummyHash;

  AuthService(Database db, PasswordEncoder passwords, EventHub hub) {
    this.db = db;
    this.passwords = passwords;
    this.hub = hub;
    dummyHash = passwords.encode(UUID.randomUUID().toString());
  }

  Actor current(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    String id = session == null ? null : (String) session.getAttribute("userId");
    if (id == null) return null;
    List<Map<String, Object>> found =
        db.rows("SELECT id,username,display_name,role FROM users WHERE id=?", id);
    return found.isEmpty() ? null : actor(found.get(0));
  }

  Actor require(HttpServletRequest request) {
    Actor user = current(request);
    if (user == null) throw new ApiException(401, "请先登录", "LOGIN_REQUIRED");
    return user;
  }

  Actor admin(HttpServletRequest request) {
    Actor user = require(request);
    if (!user.role().equals("ADMIN")) throw new ApiException(403, "需要平台管理员权限");
    return user;
  }

  Actor login(Credentials input, HttpServletRequest request) {
    rateLimit(request);
    List<Map<String, Object>> found =
        db.rows("SELECT * FROM users WHERE username=?", input.username().toLowerCase(Locale.ROOT));
    if (input.password().getBytes(StandardCharsets.UTF_8).length > 72
        || !passwords.matches(
            input.password(),
            found.isEmpty() ? dummyHash : Database.str(found.get(0), "passwordHash")))
      throw new ApiException(401, "账号或密码不正确");
    Actor actor = actor(found.get(0));
    if (input.role() != null && !input.role().equals(actor.role()))
      throw new ApiException(403, "账号与所选身份不符，请选择正确的登录入口", "ROLE_MISMATCH");
    establish(actor, request);
    return actor;
  }

  @Transactional
  public Actor register(Registration input, HttpServletRequest request) {
    rateLimit(request);
    if (input.password().getBytes(StandardCharsets.UTF_8).length > 72)
      throw new ApiException(400, "密码长度不能超过 72 字节");
    String role = input.role() == null ? "CUSTOMER" : input.role();
    if (!List.of("CUSTOMER", "MERCHANT").contains(role)) throw new ApiException(400, "仅开放顾客和商家注册");
    String username = input.username().toLowerCase(Locale.ROOT);
    String id = db.id();
    db.update(
        "INSERT INTO users(id,username,password_hash,display_name,role) VALUES(?,?,?,?,?)",
        id,
        username,
        passwords.encode(input.password()),
        input.displayName().trim(),
        role);
    Actor actor = new Actor(id, username, input.displayName().trim(), role);
    establish(actor, request);
    return actor;
  }

  void logout(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session != null) {
      hub.disconnect(session.getId());
      session.invalidate();
    }
  }

  private void establish(Actor actor, HttpServletRequest request) {
    logout(request);
    request.getSession(true).setAttribute("userId", actor.id());
  }

  private Actor actor(Map<String, Object> row) {
    return new Actor(
        Database.str(row, "id"),
        Database.str(row, "username"),
        Database.str(row, "displayName"),
        Database.str(row, "role"));
  }

  private synchronized void rateLimit(HttpServletRequest request) {
    long now = System.currentTimeMillis();
    attempts
        .entrySet()
        .removeIf(
            e ->
                e.getValue().isEmpty() || e.getValue().get(e.getValue().size() - 1) < now - 300000);
    if (!attempts.containsKey(request.getRemoteAddr()) && attempts.size() >= 10000) {
      attempts.remove(attempts.keySet().iterator().next());
    }
    List<Long> history =
        attempts.computeIfAbsent(request.getRemoteAddr(), key -> new ArrayList<>());
    history.removeIf(t -> t < now - 300000);
    if (history.size() >= 30) throw new ApiException(429, "尝试过于频繁，请 5 分钟后重试");
    history.add(now);
  }
}
