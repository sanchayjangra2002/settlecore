package com.settlecore;

import com.fasterxml.jackson.databind.*;
import com.settlecore.domain.*;
import com.settlecore.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:settlecore-test;DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop"})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SettleCoreTests {
  @Autowired MockMvc mvc;
  private final ObjectMapper json = new ObjectMapper();
  private static String token; private static String paymentId;

  @Test void ledgerAlwaysBalances() {
    for (long amt : new long[]{100, 99900, 499900, 1234567}) {
      LedgerService.assertBalanced(LedgerService.paymentLines(amt));
      LedgerService.assertBalanced(LedgerService.refundLines(amt));
    }
    var lines = LedgerService.paymentLines(100000);
    assertEquals(100000, lines.stream().mapToLong(LedgerService.Line::debit).sum());
    assertEquals(98000, lines.stream().filter(l -> l.account().equals("merchant_balance"))
        .findFirst().orElseThrow().credit()); // 2% fee
  }

  @Test void stateMachineRejectsInvalidTransitions() {
    assertTrue(PaymentStatus.created.canTransitionTo(PaymentStatus.pending));
    assertTrue(PaymentStatus.pending.canTransitionTo(PaymentStatus.succeeded));
    assertFalse(PaymentStatus.failed.canTransitionTo(PaymentStatus.succeeded));
    assertFalse(PaymentStatus.succeeded.canTransitionTo(PaymentStatus.created));
    assertFalse(PaymentStatus.refunded.canTransitionTo(PaymentStatus.partially_refunded));
  }

  @Test void reconciliationCategorises() {
    var svc = new ReconciliationService();
    Payment a = payment("a", 1000), b = payment("b", 2500), c = payment("c", 700);
    Map<String,Object> r = svc.reconcile(List.of(
        new ReconciliationService.Row("a",1000),
        new ReconciliationService.Row("b",2000),
        new ReconciliationService.Row("ghost",500)), List.of(a,b,c));
    Map<?,?> summary = (Map<?,?>) r.get("summary");
    assertEquals(1, summary.get("matched"));
    assertEquals(1, summary.get("amount_mismatched"));
    assertEquals(1, summary.get("missing_in_ledger"));
    assertEquals(1, summary.get("missing_in_settlement"));
  }
  private Payment payment(String ref, long amount) {
    Payment p = new Payment(); p.reference = ref; p.amountPaise = amount; p.status = PaymentStatus.succeeded; return p;
  }

  private JsonNode call(MockHttpServletRequestBuilder req, int expected) throws Exception {
    MvcResult res = mvc.perform(req).andExpect(status().is(expected)).andReturn();
    return json.readTree(res.getResponse().getContentAsString());
  }
  private MockHttpServletRequestBuilder authed(MockHttpServletRequestBuilder req) {
    return req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
  }

  @Test @Order(1) void registerAndIdempotency() throws Exception {
    JsonNode reg = call(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
        .content("{\"name\":\"Test Merchant\",\"email\":\"test@example.com\",\"password\":\"password123\"}"), 201);
    token = reg.get("token").asText();
    String body = "{\"amount_paise\":50000,\"description\":\"Idempotency test\",\"reference\":\"idem_ref_1\"}";
    JsonNode first = call(authed(post("/api/payments")).header("Idempotency-Key","key-123").content(body), 201);
    paymentId = first.get("payment").get("id").asText();
    JsonNode replay = call(authed(post("/api/payments")).header("Idempotency-Key","key-123").content(body), 200);
    assertEquals(paymentId, replay.get("payment").get("id").asText());
    assertTrue(replay.get("idempotent_replay").asBoolean());
    JsonNode conflict = call(authed(post("/api/payments")).header("Idempotency-Key","key-123")
        .content(body.replace("50000","60000")), 409);
    assertEquals("idempotency_conflict", conflict.get("error").get("code").asText());
  }

  @Test @Order(2) void checkoutLedgerAndBalance() throws Exception {
    JsonNode r = call(authed(post("/api/payments/"+paymentId+"/checkout")).content("{\"outcome\":\"success\"}"), 200);
    assertEquals("succeeded", r.get("payment").get("status").asText());
    assertEquals(49000, r.get("balance_paise").asLong()); // 50000 - 2% fee
    JsonNode detail = call(authed(get("/api/payments/"+paymentId)), 200);
    long debits = 0, credits = 0;
    for (JsonNode e : detail.get("ledger_entries")) { debits += e.get("debit_paise").asLong(); credits += e.get("credit_paise").asLong(); }
    assertEquals(debits, credits);
    call(authed(post("/api/payments/"+paymentId+"/checkout")).content("{\"outcome\":\"success\"}"), 409);
  }

  @Test @Order(3) void refundLimits() throws Exception {
    call(authed(post("/api/payments/"+paymentId+"/refunds")).content("{\"amount_paise\":50001}"), 400);
    JsonNode part = call(authed(post("/api/payments/"+paymentId+"/refunds"))
        .content("{\"amount_paise\":20000,\"reason\":\"partial\"}"), 201);
    assertEquals("partially_refunded", part.get("payment").get("status").asText());
    JsonNode rest = call(authed(post("/api/payments/"+paymentId+"/refunds")).content("{\"amount_paise\":30000}"), 201);
    assertEquals("refunded", rest.get("payment").get("status").asText());
    call(authed(post("/api/payments/"+paymentId+"/refunds")).content("{\"amount_paise\":1}"), 409);
  }

  @Test @Order(4) void reconciliationEndpoint() throws Exception {
    String csv = "reference,amount_paise\\nidem_ref_1,50000\\nunknown_ref,12300\\n";
    JsonNode r = call(authed(post("/api/reconciliation")).content("{\"csv\":\""+csv+"\"}"), 201);
    assertEquals(1, r.get("summary").get("matched").asInt());
    assertEquals(1, r.get("summary").get("missing_in_ledger").asInt());
  }

  @Test @Order(5) void webhookFailureRecordedAndReplayable() throws Exception {
    call(authed(post("/api/webhooks")).content("{\"url\":\"http://127.0.0.1:9/hook\"}"), 201);
    JsonNode p = call(authed(post("/api/payments"))
        .content("{\"amount_paise\":10000,\"reference\":\"wh_ref_1\"}"), 201);
    call(authed(post("/api/payments/"+p.get("payment").get("id").asText()+"/checkout"))
        .content("{\"outcome\":\"success\"}"), 200);
    Thread.sleep(800);
    JsonNode list = call(authed(get("/api/webhooks")), 200);
    JsonNode event = null;
    for (JsonNode e : list.get("events")) if (e.get("type").asText().equals("payment.succeeded")) event = e;
    assertNotNull(event);
    assertTrue(event.get("attempts").asInt() >= 1);
    assertFalse(event.get("last_error").isNull());
    JsonNode replay = call(authed(post("/api/webhooks/events/"+event.get("id").asText()+"/replay")).content("{}"), 200);
    assertTrue(replay.get("deliveries").size() >= 2);
  }

  @Test @Order(6) void viewerCannotCreatePayments() throws Exception {
    JsonNode v = call(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
        .content("{\"name\":\"Viewer\",\"email\":\"viewer2@example.com\",\"password\":\"password123\",\"role\":\"viewer\"}"), 201);
    mvc.perform(post("/api/payments").header("Authorization","Bearer "+v.get("token").asText())
        .contentType(MediaType.APPLICATION_JSON).content("{\"amount_paise\":1000}"))
        .andExpect(status().is(403));
  }

  @Test void demoSeedLoginWorks() throws Exception {
    JsonNode r = call(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
        .content("{\"email\":\"demo@settlecore.dev\",\"password\":\"Demo@12345\"}"), 200);
    assertEquals("demo@settlecore.dev", r.get("merchant").get("email").asText());
  }
}
