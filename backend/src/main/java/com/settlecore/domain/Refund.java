package com.settlecore.domain;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="refunds")
public class Refund {
  @Id public String id; @Column(name="payment_id") public String paymentId; @Column(name="merchant_id") public String merchantId;
  @Column(name="amount_paise") public long amountPaise; public String status; public String reason;
  @Column(name="created_at") public Instant createdAt;
}
