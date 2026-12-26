package com.settlecore.repository;
import com.settlecore.domain.*;
import org.springframework.data.jpa.repository.*;
import java.time.Instant; import java.util.*;
public interface WebhookDeliveryRepository extends JpaRepository<WebhookDelivery,String> { List<WebhookDelivery> findByEventIdOrderByAttemptAsc(String eventId); }
