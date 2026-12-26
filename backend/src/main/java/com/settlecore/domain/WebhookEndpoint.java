package com.settlecore.domain;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="webhook_endpoints")
public class WebhookEndpoint {
  @Id public String id; @Column(name="merchant_id") public String merchantId; public String url; public String secret;
  @Column(name="created_at") public Instant createdAt;
}
