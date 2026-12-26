package com.settlecore.domain;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="audit_logs")
public class AuditLog {
  @Id public String id; @Column(name="merchant_id") public String merchantId; public String actor; public String action;
  public String entity; @Column(name="entity_id") public String entityId; @Column(length=2000) public String details;
  @Column(name="created_at") public Instant createdAt;
}
