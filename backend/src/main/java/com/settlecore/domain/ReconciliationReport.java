package com.settlecore.domain;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="reconciliation_reports")
public class ReconciliationReport {
  @Id public String id; @Column(name="merchant_id") public String merchantId;
  @Column(length=20000) public String result; @Column(name="created_at") public Instant createdAt;
}
