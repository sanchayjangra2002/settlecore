package com.settlecore.controller;
import com.settlecore.domain.*; import java.util.*;
/** API views: explicit snake_case maps so the JSON contract is stable
 *  and internal fields (password hashes, key hashes, secrets) never leak. */
public final class Views {
  private Views(){}
  public static Map<String,Object> merchant(Merchant m){ return map("id",m.id,"name",m.name,"email",m.email,"role",m.role,"created_at",str(m.createdAt)); }
  public static Map<String,Object> payment(Payment p){ return map("id",p.id,"merchant_id",p.merchantId,"reference",p.reference,
    "amount_paise",p.amountPaise,"currency",p.currency,"status",p.status.name(),"description",p.description,
    "customer_email",p.customerEmail,"fee_paise",p.feePaise,"refunded_paise",p.refundedPaise,
    "created_at",str(p.createdAt),"updated_at",str(p.updatedAt)); }
  public static Map<String,Object> refund(Refund r){ return map("id",r.id,"payment_id",r.paymentId,"amount_paise",r.amountPaise,"status",r.status,"reason",r.reason,"created_at",str(r.createdAt)); }
  public static Map<String,Object> ledger(LedgerEntry e){ return map("id",e.id,"txn_id",e.txnId,"payment_id",e.paymentId,"refund_id",e.refundId,
    "account",e.account,"debit_paise",e.debitPaise,"credit_paise",e.creditPaise,"memo",e.memo,"created_at",str(e.createdAt)); }
  public static Map<String,Object> audit(AuditLog a){ return map("id",a.id,"actor",a.actor,"action",a.action,"entity",a.entity,"entity_id",a.entityId,"details",a.details,"created_at",str(a.createdAt)); }
  public static Map<String,Object> endpoint(WebhookEndpoint e){ return map("id",e.id,"url",e.url,"created_at",str(e.createdAt)); }
  public static Map<String,Object> event(WebhookEvent e,List<WebhookDelivery> ds){
    Map<String,Object> m=map("id",e.id,"type",e.type,"payload",e.payload,"status",e.status,"attempts",e.attempts,
      "next_attempt_at",str(e.nextAttemptAt),"last_error",e.lastError,"created_at",str(e.createdAt));
    m.put("deliveries",ds.stream().map(d->map("id",d.id,"attempt",d.attempt,"status_code",d.statusCode,"error",d.error,"created_at",str(d.createdAt))).toList());
    return m;
  }
  public static Map<String,Object> apiKey(ApiKey k){ return map("id",k.id,"name",k.name,"prefix",k.prefix,"created_at",str(k.createdAt),"last_used_at",str(k.lastUsedAt)); }
  static String str(Object o){ return o==null?null:o.toString(); }
  static Map<String,Object> map(Object... kv){ Map<String,Object> m=new LinkedHashMap<>(); for(int i=0;i<kv.length;i+=2) m.put((String)kv[i],kv[i+1]); return m; }
}
