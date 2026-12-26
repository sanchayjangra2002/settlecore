package com.settlecore.domain;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="ledger_entries")
public class LedgerEntry {
  @Id public String id; @Column(name="txn_id") public String txnId; @Column(name="merchant_id") public String merchantId;
  @Column(name="payment_id") public String paymentId; @Column(name="refund_id") public String refundId;
  public String account; @Column(name="debit_paise") public long debitPaise; @Column(name="credit_paise") public long creditPaise;
  public String memo; @Column(name="created_at") public Instant createdAt;
  public LedgerEntry(){} public LedgerEntry(String txn,String merchant,String payment,String refund,String account,long debit,long credit,String memo){
    this.id="led_"+java.util.UUID.randomUUID().toString().substring(0,12); this.txnId=txn; this.merchantId=merchant; this.paymentId=payment; this.refundId=refund;
    this.account=account; this.debitPaise=debit; this.creditPaise=credit; this.memo=memo; this.createdAt=Instant.now(); }
}
