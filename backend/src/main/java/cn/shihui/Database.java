package cn.shihui;

import java.sql.Types;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class Database {
  final JdbcTemplate jdbc;
  final Clock clock;

  Database(JdbcTemplate jdbc, Clock clock) {
    this.jdbc = jdbc;
    this.clock = clock;
  }

  String id() {
    return UUID.randomUUID().toString();
  }

  LocalDateTime now() {
    return LocalDateTime.now(clock);
  }

  int update(String sql, Object... args) {
    return jdbc.update(sql, args);
  }

  int count(String sql, Object... args) {
    return Objects.requireNonNull(jdbc.queryForObject(sql, Integer.class, args));
  }

  List<Map<String, Object>> rows(String sql, Object... args) {
    return jdbc.query(
        sql,
        (rs, index) -> {
          Map<String, Object> row = new LinkedHashMap<>();
          for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
            String label = rs.getMetaData().getColumnLabel(i).toLowerCase(Locale.ROOT);
            StringBuilder key = new StringBuilder();
            boolean upper = false;
            for (char c : label.toCharArray()) {
              if (c == '_') upper = true;
              else {
                key.append(upper ? Character.toUpperCase(c) : c);
                upper = false;
              }
            }
            Object value = switch (rs.getMetaData().getColumnType(i)) {
              case Types.CLOB -> rs.getString(i);
              // Business times are local to the configured database session.
              case Types.TIMESTAMP -> rs.getObject(i, LocalDateTime.class);
              default -> rs.getObject(i);
            };
            row.put(key.toString(), value);
          }
          return row;
        },
        args);
  }

  Map<String, Object> one(String sql, Object... args) {
    return rows(sql, args).stream().findFirst().orElseThrow(ApiException::missing);
  }

  static String str(Map<String, Object> row, String key) {
    return Objects.toString(row.get(key), "");
  }

  static int number(Map<String, Object> row, String key) {
    return ((Number) row.get(key)).intValue();
  }

  static LocalDateTime time(Map<String, Object> row, String key) {
    return (LocalDateTime) row.get(key);
  }
}
