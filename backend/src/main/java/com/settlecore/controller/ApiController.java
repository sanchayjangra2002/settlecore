package com.settlecore.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.settlecore.domain.*;
import com.settlecore.repository.*;
import com.settlecore.security.*;
import com.settlecore.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ApiController {
  private final MerchantRepository merchants; private final ApiKeyRepository apiKeys;
  private final PaymentRepository payments; private final RefundRepository refunds;
  private final LedgerEntryRepository ledger; private final WebhookEndpointRepository endpoints;
  private final WebhookEventRepository events; private final WebhookDeliveryRepository deliveries;
  private final AuditLogRepository auditLogs; private final ReconciliationReportRepository reports;
  private final PasswordEncoder encoder; private final JwtService jwt;
  private final LedgerService ledgerService; private final WebhookService webhookService;
  private final AuditService audit; private final ReconciliationService reconciliation;
  private final ObjectMapper json = new ObjectMapper();

  public ApiController(MerchantRepository merchants, ApiKeyRepository apiKeys, PaymentRepository payments,
      RefundRepository refunds, LedgerEntryRepository ledger, WebhookEndpointRepository endpoints,
      WebhookEventRepository events, WebhookDeliveryRepository deliveries, AuditLogRepository auditLogs,
      ReconciliationReportRepository reports, PasswordEncoder encoder, JwtService jwt,
      LedgerService ledgerService, WebhookService webhookService, AuditService audit,
      ReconciliationService reconciliation) {
    this.merchants=merchants; this.apiKeys=apiKeys; this.payments=payments; this.refunds=refunds;
    this.ledger=ledger; this.endpoints=endpoints; this.events=events; this.deliveries=deliveries;
    this.auditLogs=auditLogs; this.reports=reports; this.encoder=encoder; this.jwt=jwt;
    this.ledgerService=ledgerService; this.webhookService=webhookService; this.audit=audit;
    this.reconciliation=reconciliation;
  }

  private static String uid(String p){ return p+"_"+UUID.randomUUID().toString().substring(0,12); }
  private void requireAdmin(AuthPrincipal user){
    if(!user.isAdmin()) throw new ApiException(403,"forbidden","Admin role required for this action");
  }

  // ---------- health & auth ----------
  @GetMapping("/health")
  public Map<String,Object> health(){ return Map.of("status","ok","service","settlecore","time",Instant.now().toString()); }

  public record RegisterRequest(@NotBlank @Size(min=2) String name, @Email @NotBlank String email,
                                @NotBlank @Size(min=8) String password, String role) {}
  public record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {}

  @PostMapping("/auth/register")
  public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest req){
    if(merchants.findByEmail(req.email()).isPresent()) throw ApiException.conflict("Email already registered");
    String role = "viewer".equals(req.role()) ? "viewer" : "admin";
    Merchant m = merchants.save(new Merchant(uid("mer"), req.name(), req.email(), encoder.encode(req.password()), role));
    audit.log(m.id, m.email, "merchant.registered", "merchant", m.id, "{}");
    return ResponseEntity.status(201).body(Map.of("token", jwt.issue(m), "merchant", Views.merchant(m)));
  }

  @PostMapping("/auth/login")
  public Map<String,Object> login(@Valid @RequestBody LoginRequest req){
    Merchant m = merchants.findByEmail(req.email())
        .filter(x -> encoder.matches(req.password(), x.passwordHash))
        .orElseThrow(() -> new ApiException(401,"unauthorized","Invalid email or password"));
    audit.log(m.id, m.email, "merchant.login", "merchant", m.id, "{}");
    return Map.of("token", jwt.issue(m), "merchant", Views.merchant(m));
  }

  @GetMapping("/me")
  public Map<String,Object> me(@AuthenticationPrincipal AuthPrincipal user){
    return Map.of("merchant", Map.of("id",user.id(),"name",user.name(),"email",user.email(),"role",user.role()),
                  "balance_paise", ledgerService.balance(user.id()));
  }

  // ---------- API keys ----------
  public record ApiKeyRequest(String name) {}
  @PostMapping("/api-keys")
  public ResponseEntity<?> createApiKey(@AuthenticationPrincipal AuthPrincipal user, @RequestBody(required=false) ApiKeyRequest req){
    requireAdmin(user);
    String raw = "sk_test_" + UUID.randomUUID().toString().replace("-","") + UUID.randomUUID().toString().substring(0,8);
    ApiKey k = new ApiKey(); k.id=uid("key"); k.merchantId=user.id();
    k.name = (req==null||req.name()==null||req.name().isBlank()) ? "Default key" : req.name();
    k.keyHash = AuthFilter.sha256(raw); k.prefix = raw.substring(0,12); k.createdAt = Instant.now();
    apiKeys.save(k);
    audit.log(user.id(), user.email(), "api_key.created", "api_key", k.id, "{\"name\":\""+k.name+"\"}");
    return ResponseEntity.status(201).body(Map.of("id",k.id,"name",k.name,"prefix",k.prefix,"api_key",raw,
        "note","Shown once. Store it securely; only its hash is kept."));
  }
  @GetMapping("/api-keys")
  public Map<String,Object> listApiKeys(@AuthenticationPrincipal AuthPrincipal user){
    return Map.of("api_keys", apiKeys.findByMerchantIdOrderByCreatedAtDesc(user.id()).stream().map(Views::apiKey).toList());
  }

  // ---------- overview ----------
  @GetMapping("/overview")
  public Map<String,Object> overview(@AuthenticationPrincipal AuthPrincipal user){
    List<Payment> all = payments.findByMerchantIdOrderByCreatedAtDesc(user.id());
    Set<PaymentStatus> paid = Set.of(PaymentStatus.succeeded, PaymentStatus.partially_refunded, PaymentStatus.refunded);
    long volume = all.stream().filter(p->paid.contains(p.status)).mapToLong(p->p.amountPaise).sum();
    long succeeded = all.stream().filter(p->paid.contains(p.status)).count();
    long attempted = succeeded + all.stream().filter(p->p.status==PaymentStatus.failed).count();
    Map<String,Map<String,Object>> byStatus = new LinkedHashMap<>();
    for(Payment p: all){
      Map<String,Object> row = byStatus.computeIfAbsent(p.status.name(),
          s -> new LinkedHashMap<>(Map.of("status",s,"c",0L,"total",0L)));
      row.put("c", (Long)row.get("c")+1); row.put("total", (Long)row.get("total")+p.amountPaise);
    }
    Map<String,Object> out = new LinkedHashMap<>();
    out.put("balance_paise", ledgerService.balance(user.id()));
    out.put("volume_paise", volume); out.put("total_payments", all.size());
    out.put("success_rate", attempted==0 ? 0 : Math.round(succeeded*1000.0/attempted)/10.0);
    out.put("by_status", new ArrayList<>(byStatus.values()));
    return out;
  }

  // ---------- payments ----------
  public record CreatePaymentRequest(
      @NotNull @Positive @Max(100_000_000) @com.fasterxml.jackson.annotation.JsonProperty("amount_paise") Long amountPaise,
      @Size(max=200) String description,
      @Email @com.fasterxml.jackson.annotation.JsonProperty("customer_email") String customerEmail,
      @Size(min=3,max=64) String reference) {}

  @PostMapping("/payments")
  @Transactional
  public ResponseEntity<?> createPayment(@AuthenticationPrincipal AuthPrincipal user,
      @Valid @RequestBody CreatePaymentRequest req,
      @RequestHeader(value="Idempotency-Key", required=false) String idempotencyKey){
    requireAdmin(user);
    String requestHash = AuthFilter.sha256(req.amountPaise()+"|"+req.description()+"|"+req.customerEmail()+"|"+req.reference());
    if(idempotencyKey!=null && !idempotencyKey.isBlank()){
      Optional<Payment> existing = payments.findByMerchantIdAndIdempotencyKey(user.id(), idempotencyKey);
      if(existing.isPresent()){
        if(!existing.get().requestHash.equals(requestHash))
          throw new ApiException(409,"idempotency_conflict","Idempotency-Key was already used with a different payload");
        return ResponseEntity.ok(Map.of("payment", Views.payment(existing.get()), "idempotent_replay", true));
      }
    }
    String reference = (req.reference()==null||req.reference().isBlank())
        ? "pay_ref_"+UUID.randomUUID().toString().substring(0,12) : req.reference();
    if(payments.findByReference(reference).isPresent()) throw ApiException.conflict("Reference already exists");
    Payment p = new Payment();
    p.id=uid("pay"); p.merchantId=user.id(); p.reference=reference; p.amountPaise=req.amountPaise();
    p.status=PaymentStatus.created; p.description=req.description(); p.customerEmail=req.customerEmail();
    p.feePaise=LedgerService.feeFor(req.amountPaise()); p.refundedPaise=0;
    p.idempotencyKey=(idempotencyKey==null||idempotencyKey.isBlank())?null:idempotencyKey;
    p.requestHash=requestHash; p.createdAt=Instant.now(); p.updatedAt=Instant.now();
    payments.save(p);
    audit.log(user.id(), user.email(), "payment.created", "payment", p.id,
        "{\"amount_paise\":"+p.amountPaise+",\"reference\":\""+reference+"\"}");
    return ResponseEntity.status(201).body(Map.of("payment", Views.payment(p), "checkout_url", "/checkout/"+p.id));
  }

  @GetMapping("/payments")
  public Map<String,Object> listPayments(@AuthenticationPrincipal AuthPrincipal user,
      @RequestParam(required=false) String status){
    List<Payment> rows = (status==null||status.isBlank())
        ? payments.findByMerchantIdOrderByCreatedAtDesc(user.id())
        : payments.findByMerchantIdAndStatusOrderByCreatedAtDesc(user.id(), PaymentStatus.valueOf(status));
    return Map.of("payments", rows.stream().map(Views::payment).toList());
  }

  private Payment ownPayment(AuthPrincipal user, String id){
    return payments.findByIdAndMerchantId(id, user.id()).orElseThrow(() -> ApiException.notFound("Payment"));
  }

  @GetMapping("/payments/{id}")
  public Map<String,Object> paymentDetail(@AuthenticationPrincipal AuthPrincipal user, @PathVariable String id){
    Payment p = ownPayment(user,id);
    Map<String,Object> out = new LinkedHashMap<>();
    out.put("payment", Views.payment(p));
    out.put("ledger_entries", ledger.findByPaymentIdOrderByCreatedAtAsc(p.id).stream().map(Views::ledger).toList());
    out.put("refunds", refunds.findByPaymentIdOrderByCreatedAtDesc(p.id).stream().map(Views::refund).toList());
    out.put("timeline", auditLogs.findByEntityAndEntityIdOrderByCreatedAtAsc("payment", p.id).stream().map(Views::audit).toList());
    return out;
  }

  public record CheckoutRequest(@NotBlank String outcome) {}

  @PostMapping("/payments/{id}/checkout")
  @Transactional
  public Map<String,Object> checkout(@AuthenticationPrincipal AuthPrincipal user, @PathVariable String id,
      @Valid @RequestBody CheckoutRequest req){
    requireAdmin(user);
    if(!Set.of("success","failure").contains(req.outcome()))
      throw ApiException.badRequest("validation_error","outcome must be success or failure");
    Payment p = ownPayment(user,id);
    transition(p, PaymentStatus.pending);
    audit.log(user.id(), user.email(), "payment.pending", "payment", p.id, "{}");
    if(req.outcome().equals("failure")){
      transition(p, PaymentStatus.failed);
      audit.log(user.id(), user.email(), "payment.failed", "payment", p.id, "{}");
      emit(user, "payment.failed", p, null);
    } else {
      transition(p, PaymentStatus.succeeded);
      ledgerService.write(user.id(), p.id, null, LedgerService.paymentLines(p.amountPaise));
      audit.log(user.id(), user.email(), "payment.succeeded", "payment", p.id,
          "{\"amount_paise\":"+p.amountPaise+",\"fee_paise\":"+p.feePaise+"}");
      emit(user, "payment.succeeded", p, null);
    }
    return Map.of("payment", Views.payment(p), "balance_paise", ledgerService.balance(user.id()));
  }

  private void transition(Payment p, PaymentStatus to){
    if(!p.status.canTransitionTo(to))
      throw ApiException.invalidTransition("Invalid payment transition: "+p.status+" -> "+to);
    p.status = to; p.updatedAt = Instant.now(); payments.save(p);
  }

  public record RefundRequest(
      @NotNull @Positive @com.fasterxml.jackson.annotation.JsonProperty("amount_paise") Long amountPaise,
      @Size(max=200) String reason) {}

  @PostMapping("/payments/{id}/refunds")
  @Transactional
  public ResponseEntity<?> refund(@AuthenticationPrincipal AuthPrincipal user, @PathVariable String id,
      @Valid @RequestBody RefundRequest req){
    requireAdmin(user);
    Payment p = ownPayment(user,id);
    if(p.status!=PaymentStatus.succeeded && p.status!=PaymentStatus.partially_refunded)
      throw ApiException.invalidTransition("Cannot refund a payment in status "+p.status);
    long remaining = p.amountPaise - p.refundedPaise;
    if(req.amountPaise() > remaining)
      throw ApiException.badRequest("refund_exceeds_payment",
          "Refund exceeds remaining refundable amount of "+remaining+" paise");
    Refund r = new Refund(); r.id=uid("ref"); r.paymentId=p.id; r.merchantId=user.id();
    r.amountPaise=req.amountPaise(); r.status="succeeded"; r.reason=req.reason(); r.createdAt=Instant.now();
    refunds.save(r);
    p.refundedPaise += req.amountPaise();
    p.status = (req.amountPaise()==remaining) ? PaymentStatus.refunded : PaymentStatus.partially_refunded;
    p.updatedAt = Instant.now(); payments.save(p);
    ledgerService.write(user.id(), p.id, r.id, LedgerService.refundLines(req.amountPaise()));
    audit.log(user.id(), user.email(), "refund.created", "payment", p.id,
        "{\"refund_id\":\""+r.id+"\",\"amount_paise\":"+req.amountPaise()+"}");
    emit(user, "refund.created", p, r);
    return ResponseEntity.status(201).body(Map.of("refund", Views.refund(r), "payment", Views.payment(p),
        "balance_paise", ledgerService.balance(user.id())));
  }

  @GetMapping("/ledger")
  public Map<String,Object> ledger(@AuthenticationPrincipal AuthPrincipal user){
    return Map.of("balance_paise", ledgerService.balance(user.id()),
        "entries", ledger.findTop200ByMerchantIdOrderByCreatedAtDesc(user.id()).stream().map(Views::ledger).toList());
  }

  private void emit(AuthPrincipal user, String type, Payment p, Refund r){
    try{
      Map<String,Object> data = new LinkedHashMap<>();
      data.put("payment_id", p.id); data.put("reference", p.reference);
      data.put("amount_paise", r!=null ? r.amountPaise : p.amountPaise);
      data.put("status", p.status.name());
      if(r!=null) data.put("refund_id", r.id);
      if(type.equals("payment.succeeded")) data.put("fee_paise", p.feePaise);
      String payload = json.writeValueAsString(Map.of(
          "id", uid("evt"), "type", type, "created_at", Instant.now().toString(), "data", data));
      webhookService.emit(user.id(), type, payload);
    }catch(Exception ignored){ /* webhooks must never break payments */ }
  }

  // ---------- webhooks ----------
  public record WebhookRequest(@NotBlank String url) {}
  @PostMapping("/webhooks")
  public ResponseEntity<?> createWebhook(@AuthenticationPrincipal AuthPrincipal user, @Valid @RequestBody WebhookRequest req){
    requireAdmin(user);
    try{ new java.net.URI(req.url()).toURL(); }
    catch(Exception e){ throw ApiException.badRequest("validation_error","url must be a valid URL"); }
    WebhookEndpoint ep = new WebhookEndpoint();
    ep.id=uid("whk"); ep.merchantId=user.id(); ep.url=req.url();
    ep.secret="whsec_"+UUID.randomUUID().toString().replace("-","").substring(0,24); ep.createdAt=Instant.now();
    endpoints.save(ep);
    audit.log(user.id(), user.email(), "webhook.created", "webhook", ep.id, "{\"url\":\""+req.url()+"\"}");
    Map<String,Object> view = new LinkedHashMap<>(Views.endpoint(ep)); view.put("secret", ep.secret);
    return ResponseEntity.status(201).body(Map.of("endpoint", view,
        "note","Use the secret to verify the x-settlecore-signature HMAC-SHA256 header."));
  }
  @GetMapping("/webhooks")
  public Map<String,Object> listWebhooks(@AuthenticationPrincipal AuthPrincipal user){
    return Map.of(
      "endpoints", endpoints.findByMerchantIdOrderByCreatedAtDesc(user.id()).stream().map(Views::endpoint).toList(),
      "events", events.findTop100ByMerchantIdOrderByCreatedAtDesc(user.id()).stream()
          .map(e -> Views.event(e, deliveries.findByEventIdOrderByAttemptAsc(e.id))).toList());
  }
  @PostMapping("/webhooks/events/{id}/replay")
  public Map<String,Object> replay(@AuthenticationPrincipal AuthPrincipal user, @PathVariable String id){
    requireAdmin(user);
    WebhookEvent ev = events.findByIdAndMerchantId(id, user.id())
        .orElseThrow(() -> ApiException.notFound("Webhook event"));
    ev.status="pending"; ev.attempts=0; ev.lastError=null; ev.nextAttemptAt=Instant.now(); events.save(ev);
    audit.log(user.id(), user.email(), "webhook.replayed", "webhook_event", ev.id, "{}");
    webhookService.deliver(ev.id);
    WebhookEvent fresh = events.findById(ev.id).orElseThrow();
    return Map.of("event", Views.event(fresh, deliveries.findByEventIdOrderByAttemptAsc(ev.id)),
                  "deliveries", deliveries.findByEventIdOrderByAttemptAsc(ev.id).stream()
                      .map(d -> Map.of("id",d.id,"attempt",d.attempt)).toList());
  }

  // ---------- reconciliation ----------
  public record ReconRequest(@NotBlank @Size(min=10) String csv) {}
  @PostMapping("/reconciliation")
  @Transactional
  public ResponseEntity<?> reconcile(@AuthenticationPrincipal AuthPrincipal user, @Valid @RequestBody ReconRequest req) throws Exception {
    requireAdmin(user);
    List<Payment> settled = payments.findByMerchantIdAndStatusIn(user.id(),
        List.of(PaymentStatus.succeeded, PaymentStatus.partially_refunded, PaymentStatus.refunded));
    Map<String,Object> result = reconciliation.reconcile(reconciliation.parseCsv(req.csv()), settled);
    ReconciliationReport report = new ReconciliationReport();
    report.id=uid("rec"); report.merchantId=user.id();
    report.result=json.writeValueAsString(result); report.createdAt=Instant.now();
    reports.save(report);
    audit.log(user.id(), user.email(), "reconciliation.run", "reconciliation", report.id,
        json.writeValueAsString(result.get("summary")));
    Map<String,Object> out = new LinkedHashMap<>(); out.put("report_id", report.id); out.putAll(result);
    return ResponseEntity.status(201).body(out);
  }

  @GetMapping("/audit-logs")
  public Map<String,Object> auditLogs(@AuthenticationPrincipal AuthPrincipal user){
    return Map.of("audit_logs", auditLogs.findTop200ByMerchantIdOrderByCreatedAtDesc(user.id())
        .stream().map(Views::audit).toList());
  }
}
