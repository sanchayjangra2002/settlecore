package com.settlecore.domain;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="webhook_deliveries")
public class WebhookDelivery {
  @Id public String id; @Column(name="event_id") public String eventId; public int attempt;
  @Column(name="status_code") public Integer statusCode; @Column(length=1000) public String error;
  @Column(name="created_at") public Instant createdAt;
}
