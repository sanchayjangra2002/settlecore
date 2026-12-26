package com.settlecore.service;
import com.settlecore.domain.*; import com.settlecore.repository.*;
import org.springframework.scheduling.annotation.Scheduled; import org.springframework.stereotype.Service;
import javax.crypto.Mac; import javax.crypto.spec.SecretKeySpec;
import java.net.URI; import java.net.http.*; import java.nio.charset.StandardCharsets;
import java.time.*; import java.util.*;
/** Webhook delivery with HMAC-SHA256 signatures, recorded attempts,
 *  exponential-ish backoff retries (max 5) and manual replay.
 *  A failing merchant endpoint never breaks the payment flow. */
@Service
public class WebhookService {
  private final WebhookEndpointRepository endpoints; private final WebhookEventRepository events; private final WebhookDeliveryRepository deliveries;
  private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
  private static final long[] BACKOFF_SECONDS={5,30,120,600};
  public WebhookService(WebhookEndpointRepository e,WebhookEventRepository ev,WebhookDeliveryRepository d){endpoints=e;events=ev;deliveries=d;}
  public void emit(String merchantId,String type,String payloadJson){
    for(WebhookEndpoint ep:endpoints.findByMerchantIdOrderByCreatedAtDesc(merchantId)){
      WebhookEvent ev=new WebhookEvent();
      ev.id="wev_"+UUID.randomUUID().toString().substring(0,12); ev.merchantId=merchantId; ev.endpointId=ep.id;
      ev.type=type; ev.payload=payloadJson; ev.status="pending"; ev.attempts=0;
      ev.nextAttemptAt=Instant.now(); ev.createdAt=Instant.now();
      events.save(ev);
      Thread.startVirtualThread(()->deliver(ev.id));
    }
  }
  public static String sign(String secret,String payload){
    try{ Mac mac=Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
      return "sha256="+HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }catch(Exception e){ throw new IllegalStateException(e); }
  }
  public synchronized void deliver(String eventId){
    WebhookEvent ev=events.findById(eventId).orElse(null); if(ev==null) return;
    WebhookEndpoint ep=endpoints.findById(ev.endpointId).orElse(null); if(ep==null) return;
    int attempt=ev.attempts+1; Integer statusCode=null; String error=null; boolean ok=false;
    try{
      HttpRequest req=HttpRequest.newBuilder(URI.create(ep.url)).timeout(Duration.ofSeconds(3))
        .header("Content-Type","application/json")
        .header("X-SettleCore-Signature",sign(ep.secret,ev.payload))
        .header("X-SettleCore-Event",ev.type).header("X-SettleCore-Event-Id",ev.id)
        .POST(HttpRequest.BodyPublishers.ofString(ev.payload)).build();
      HttpResponse<String> resp=http.send(req,HttpResponse.BodyHandlers.ofString());
      statusCode=resp.statusCode(); ok=resp.statusCode()>=200&&resp.statusCode()<300;
      if(!ok) error="HTTP "+resp.statusCode();
    }catch(Exception e){ error=e.getCause()!=null?e.getCause().getMessage():e.getMessage(); if(error==null)error=e.getClass().getSimpleName(); }
    WebhookDelivery d=new WebhookDelivery();
    d.id="del_"+UUID.randomUUID().toString().substring(0,12); d.eventId=ev.id; d.attempt=attempt;
    d.statusCode=statusCode; d.error=error; d.createdAt=Instant.now(); deliveries.save(d);
    ev.attempts=attempt;
    if(ok){ ev.status="delivered"; ev.lastError=null; ev.nextAttemptAt=null; }
    else if(attempt>=5){ ev.status="failed"; ev.lastError=error; ev.nextAttemptAt=null; }
    else { ev.status="retrying"; ev.lastError=error; ev.nextAttemptAt=Instant.now().plusSeconds(BACKOFF_SECONDS[attempt-1]); }
    events.save(ev);
  }
  @Scheduled(fixedDelay=15000)
  public void deliverDue(){
    for(WebhookEvent ev:events.findByStatusInAndNextAttemptAtLessThanEqual(List.of("pending","retrying"),Instant.now()))
      deliver(ev.id);
  }
}
