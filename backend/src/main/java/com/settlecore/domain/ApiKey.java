package com.settlecore.domain;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="api_keys")
public class ApiKey {
  @Id public String id; @Column(name="merchant_id") public String merchantId; public String name;
  @Column(name="key_hash",unique=true) public String keyHash; public String prefix;
  @Column(name="created_at") public Instant createdAt; @Column(name="last_used_at") public Instant lastUsedAt;
}
