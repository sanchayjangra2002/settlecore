package com.settlecore.domain;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="payments", uniqueConstraints=@UniqueConstraint(columnNames={"merchant_id","idempotency_key"}))
public class Payment {
  @Id public String id; @Column(name="merchant_id") public String merchantId;
  @Column(unique=true) public String reference;
  @Column(name="amount_paise") public long amountPaise; public String currency="INR";
  @Enumerated(EnumType.STRING) public PaymentStatus status;
  public String description; @Column(name="customer_email") public String customerEmail;
  @Column(name="fee_paise") public long feePaise; @Column(name="refunded_paise") public long refundedPaise;
  @Column(name="idempotency_key") public String idempotencyKey; @Column(name="request_hash") public String requestHash;
  @Column(name="created_at") public Instant createdAt; @Column(name="updated_at") public Instant updatedAt;
}
