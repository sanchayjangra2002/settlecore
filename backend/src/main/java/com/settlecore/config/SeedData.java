package com.settlecore.config;
import com.settlecore.domain.*; import com.settlecore.repository.*; import com.settlecore.service.*;
import org.springframework.boot.CommandLineRunner; import org.springframework.context.annotation.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.time.*; import java.util.*;
/** Seeds a demo merchant + realistic sample data on first run so the
 *  dashboard looks alive immediately. Demo: demo@settlecore.dev / Demo@12345 */
@Configuration
public class SeedData {
  @Bean CommandLineRunner seed(MerchantRepository merchants, PaymentRepository payments, RefundRepository refunds,
      WebhookEndpointRepository endpoints, WebhookEventRepository events, WebhookDeliveryRepository deliveries,
      LedgerService ledger, AuditService audit, PasswordEncoder encoder){
    return args -> {
      if(merchants.count()>0) return;
      Merchant demo=merchants.save(new Merchant("mer_demo","Aarav Retail (Demo)","demo@settlecore.dev",encoder.encode("Demo@12345"),"admin"));
      merchants.save(new Merchant("mer_viewer","Demo Viewer","viewer@settlecore.dev",encoder.encode("Demo@12345"),"viewer"));
      WebhookEndpoint wh=new WebhookEndpoint(); wh.id="whk_demo"; wh.merchantId=demo.id;
      wh.url="https://example.com/webhooks/settlecore"; wh.secret="whsec_demo_secret_change_me"; wh.createdAt=Instant.now();
      endpoints.save(wh);
      record Sample(long amount,PaymentStatus status,String desc,String email){}
      List<Sample> samples=List.of(
        new Sample(499900,PaymentStatus.succeeded,"Order #1042 — Wireless headphones","priya.sharma@example.com"),
        new Sample(129900,PaymentStatus.succeeded,"Order #1043 — Phone case + charger","rohan.mehta@example.com"),
        new Sample(2499900,PaymentStatus.succeeded,"Order #1044 — Laptop stand (bulk)","ops@startup.example.com"),
        new Sample(79900,PaymentStatus.failed,"Order #1045 — Bluetooth speaker","ananya@example.com"),
        new Sample(159900,PaymentStatus.partially_refunded,"Order #1046 — Smart watch strap","kabir@example.com"),
        new Sample(99900,PaymentStatus.created,"Order #1047 — USB-C hub","meera@example.com"),
        new Sample(349900,PaymentStatus.succeeded,"Order #1048 — Mechanical keyboard","dev.patel@example.com"),
        new Sample(59900,PaymentStatus.succeeded,"Order #1049 — Mouse pad XL","sara@example.com"));
      int i=0;
      for(Sample s:samples){
        Instant ts=Instant.now().minus(Duration.ofDays(samples.size()-i));
        Payment p=new Payment(); p.id="pay_demo_"+(1042+i); p.merchantId=demo.id; p.reference="demo_order_"+(1042+i);
        p.amountPaise=s.amount(); p.status=s.status(); p.description=s.desc(); p.customerEmail=s.email();
        p.feePaise=LedgerService.feeFor(s.amount()); p.createdAt=ts; p.updatedAt=ts;
        if(s.status()==PaymentStatus.partially_refunded) p.refundedPaise=40000;
        payments.save(p);
        if(s.status()==PaymentStatus.succeeded||s.status()==PaymentStatus.partially_refunded)
          ledger.write(demo.id,p.id,null,LedgerService.paymentLines(s.amount()));
        if(p.refundedPaise>0){
          Refund r=new Refund(); r.id="ref_demo_"+(1042+i); r.paymentId=p.id; r.merchantId=demo.id;
          r.amountPaise=p.refundedPaise; r.status="succeeded"; r.reason="Customer returned one item"; r.createdAt=ts;
          refunds.save(r); ledger.write(demo.id,p.id,r.id,LedgerService.refundLines(p.refundedPaise));
        }
        audit.log(demo.id,demo.email,"payment."+s.status().name(),"payment",p.id,
          "{\"amount_paise\":"+s.amount()+",\"reference\":\""+p.reference+"\",\"seeded\":true}");
        if(s.status()==PaymentStatus.succeeded||s.status()==PaymentStatus.failed){
          String type=s.status()==PaymentStatus.succeeded?"payment.succeeded":"payment.failed";
          WebhookEvent ev=new WebhookEvent(); ev.id="wev_demo_"+(1042+i); ev.merchantId=demo.id; ev.endpointId=wh.id;
          ev.type=type; ev.createdAt=ts; ev.attempts=s.status()==PaymentStatus.succeeded?1:5;
          ev.status=s.status()==PaymentStatus.succeeded?"delivered":"failed";
          ev.lastError=s.status()==PaymentStatus.succeeded?null:"HTTP 404 (demo endpoint)";
          ev.payload="{\"id\":\"evt_demo_"+(1042+i)+"\",\"type\":\""+type+"\",\"data\":{\"payment_id\":\""+p.id+"\",\"reference\":\""+p.reference+"\",\"amount_paise\":"+s.amount()+"}}";
          events.save(ev);
          WebhookDelivery d=new WebhookDelivery(); d.id="del_demo_"+(1042+i); d.eventId=ev.id; d.attempt=1;
          d.statusCode=s.status()==PaymentStatus.succeeded?200:404;
          d.error=s.status()==PaymentStatus.succeeded?null:"HTTP 404 (demo endpoint)"; d.createdAt=ts;
          deliveries.save(d);
        }
        i++;
      }
      System.out.println("SettleCore seeded demo merchant demo@settlecore.dev / Demo@12345");
    };
  }
}
