package cn.shihui;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
class EventHub {
  record Connection(String userId, String role, String sessionId, SseEmitter emitter) {}

  private final Map<String, Connection> connections = new ConcurrentHashMap<>();

  synchronized SseEmitter connect(String userId, String role, String sessionId, String clientId) {
    if (!clientId.matches("[a-zA-Z0-9-]{8,64}")) throw new ApiException(400, "消息连接标识无效，请刷新后重试");
    String id = sessionId + ":" + clientId;
    if (!connections.containsKey(id)
        && connections.values().stream().filter(c -> c.sessionId().equals(sessionId)).count() >= 5)
      throw new ApiException(429, "打开的页面过多，请关闭部分页面后重试");
    SseEmitter emitter = new SseEmitter(1_800_000L);
    Connection connection = new Connection(userId, role, sessionId, emitter);
    Connection previous = connections.put(id, connection);
    if (previous != null) complete(previous);
    emitter.onCompletion(() -> connections.remove(id, connection));
    emitter.onTimeout(
        () -> {
          connections.remove(id, connection);
          complete(connection);
        });
    emitter.onError(e -> connections.remove(id, connection));
    send(id, connection, "connected");
    return emitter;
  }

  void disconnect(String sessionId) {
    connections.forEach(
        (id, c) -> {
          if (c.sessionId().equals(sessionId)) {
            connections.remove(id, c);
            complete(c);
          }
        });
  }

  private final AtomicBoolean refreshAll = new AtomicBoolean();
  private final Set<String> refreshUsers = ConcurrentHashMap.newKeySet();
  private final Set<String> refreshRoles = ConcurrentHashMap.newKeySet();

  void changed() {
    afterCommit(() -> refreshAll.set(true));
  }

  void changedFor(String userId) {
    afterCommit(() -> refreshUsers.add(userId));
  }

  void changedForRole(String role) {
    afterCommit(() -> refreshRoles.add(role));
  }

  private void afterCommit(Runnable broadcast) {
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCommit() {
              broadcast.run();
            }
          });
    } else broadcast.run();
  }

  // Don't hold a transaction connection while sending SSE. Merge bursts into a single signal.
  @Scheduled(fixedDelay = 250)
  void flush() {
    boolean all = refreshAll.getAndSet(false);
    if (!all && refreshUsers.isEmpty() && refreshRoles.isEmpty()) return;
    Set<String> users = Set.copyOf(refreshUsers);
    Set<String> roles = Set.copyOf(refreshRoles);
    refreshUsers.removeAll(users);
    refreshRoles.removeAll(roles);
    connections.forEach((id, c) -> {
      if (all || roles.contains(c.role()) || users.contains(c.userId())) send(id, c, "changed");
    });
  }

  @Scheduled(fixedDelay = 20000)
  void heartbeat() {
    connections.forEach((id, c) -> send(id, c, "heartbeat"));
  }

  private void send(String id, Connection c, String event) {
    try {
      c.emitter().send(SseEmitter.event().name(event).data("{}"));
    } catch (IOException | IllegalStateException e) {
      connections.remove(id, c);
      complete(c);
    }
  }

  private void complete(Connection connection) {
    try {
      connection.emitter().complete();
    } catch (IllegalStateException ignored) {
      // The servlet may already have closed a disconnected stream.
    }
  }
}
