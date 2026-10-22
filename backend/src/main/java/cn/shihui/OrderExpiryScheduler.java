package cn.shihui;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.jobs-enabled", havingValue = "true", matchIfMissing = true)
class OrderExpiryScheduler {
  private final OrderService orders;

  OrderExpiryScheduler(OrderService orders) {
    this.orders = orders;
  }

  @Scheduled(fixedDelay = 30000, initialDelay = 10000)
  void expire() {
    orders.expire();
  }
}
