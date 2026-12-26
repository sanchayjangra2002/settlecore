package com.settlecore.service;
import com.settlecore.domain.*; import com.settlecore.repository.LedgerEntryRepository;
import org.springframework.stereotype.Service; import java.util.*;
/** Double-entry ledger: every money movement writes balanced debit/credit lines.
 *  Amounts are integer paise everywhere — never floating point for money. */
@Service
public class LedgerService {
  public static final int FEE_BPS = 200; // 2.00%
  private final LedgerEntryRepository repo;
  public LedgerService(LedgerEntryRepository repo){ this.repo=repo; }
  public static long feeFor(long amountPaise){ return Math.round(amountPaise * FEE_BPS / 10000.0); }
  public record Line(String account,long debit,long credit,String memo){}
  public static List<Line> paymentLines(long amountPaise){
    long fee=feeFor(amountPaise);
    return List.of(
      new Line("gateway_clearing",amountPaise,0,"Customer payment received via simulated gateway"),
      new Line("merchant_balance",0,amountPaise-fee,"Merchant proceeds (net of fee)"),
      new Line("fee_revenue",0,fee,"SettleCore processing fee (2%)"));
  }
  public static List<Line> refundLines(long amountPaise){
    return List.of(
      new Line("merchant_balance",amountPaise,0,"Refund deducted from merchant balance"),
      new Line("refund_clearing",0,amountPaise,"Refund payable to customer via gateway"));
  }
  public static void assertBalanced(List<Line> lines){
    long d=lines.stream().mapToLong(Line::debit).sum(), c=lines.stream().mapToLong(Line::credit).sum();
    if(d!=c) throw new IllegalStateException("Ledger not balanced: debits "+d+" != credits "+c);
    if(lines.stream().anyMatch(l->l.debit()<0||l.credit()<0)) throw new IllegalStateException("Ledger amounts must be non-negative paise");
  }
  public String write(String merchantId,String paymentId,String refundId,List<Line> lines){
    assertBalanced(lines);
    String txn="txn_"+UUID.randomUUID().toString().substring(0,12);
    for(Line l:lines) repo.save(new LedgerEntry(txn,merchantId,paymentId,refundId,l.account(),l.debit(),l.credit(),l.memo()));
    return txn;
  }
  public long balance(String merchantId){ return repo.merchantBalance(merchantId); }
}
