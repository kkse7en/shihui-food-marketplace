package cn.shihui;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(1)
class AdminBootstrap implements CommandLineRunner {
  private final Database db;
  private final PasswordEncoder passwords;
  private final String username;
  private final String password;
  private final String displayName;

  AdminBootstrap(
      Database db,
      PasswordEncoder passwords,
      @Value("${app.admin-username:}") String username,
      @Value("${app.admin-password:}") String password,
      @Value("${app.admin-name:平台管理员}") String displayName) {
    this.db = db;
    this.passwords = passwords;
    this.username = username;
    this.password = password;
    this.displayName = displayName;
  }

  @Override
  @Transactional
  public void run(String... args) {
    if (db.count("SELECT COUNT(*) FROM users WHERE role='ADMIN'") > 0) return;
    if (username.isBlank() && password.isEmpty()) return;
    if (!username.matches("[a-zA-Z0-9_]{3,32}")
        || password.length() < 12
        || password.getBytes(StandardCharsets.UTF_8).length > 72
        || displayName.isBlank()
        || displayName.length() > 40)
      throw new IllegalStateException(
          "Set a valid APP_ADMIN_USERNAME and APP_ADMIN_PASSWORD (12 to 72 bytes)");
    String login = username.toLowerCase(Locale.ROOT);
    if (db.count("SELECT COUNT(*) FROM users WHERE username=?", login) > 0)
      throw new IllegalStateException("Configured administrator username is already in use");
    db.update(
        "INSERT INTO users(id,username,password_hash,display_name,role) VALUES(?,?,?,?,'ADMIN')",
        db.id(),
        login,
        passwords.encode(password),
        displayName.trim());
  }
}
