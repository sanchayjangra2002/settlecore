package com.settlecore.domain;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="webhook_events")
public class WebhookEvent {
  @Id public String id; @Column(name="merchant_id") public String merchantId; @Column(name="endpoint_id") public String endpointId;
  public String type; @Column(length=4000) public String payload; public String status; public int attempts;
  @Column(name="next_attempt_at") public Instant nextAttemptAt; @Column(name="last_error",length=1000) public String lastError;
  @Column(name="created_at") public Instant createdAt;
}
