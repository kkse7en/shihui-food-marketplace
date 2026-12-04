package cn.shihui;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
class EventHub {
  record Connection(String userId, String sessionId, SseEmitter emitter) {}

  private final Map<String, Connection> connections = new ConcurrentHashMap<>();

  synchronized SseEmitter connect(String userId, String sessionId, String clientId) {
    if (!clientId.matches("[a-zA-Z0-9-]{8,64}")) throw new ApiException(400, "消息连接标识无效，请刷新后重试");
    String id = sessionId + ":" + clientId;
    if (!connections.containsKey(id)
        && connections.values().stream().filter(c -> c.sessionId().equals(sessionId)).count() >= 5)
      throw new ApiException(429, "打开的页面过多，请关闭部分页面后重试");
    SseEmitter emitter = new SseEmitter(1_800_000L);
    Connection connection = new Connection(userId, sessionId, emitter);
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

  void changed() {
    changedFor(null);
  }

  void changedFor(String userId) {
    Runnable broadcast = () -> connections.forEach((id, c) -> {
      if (userId == null || userId.equals(c.userId())) send(id, c, "changed");
    });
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
