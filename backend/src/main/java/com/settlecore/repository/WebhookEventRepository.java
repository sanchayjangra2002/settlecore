package com.settlecore.repository;
import com.settlecore.domain.*;
import org.springframework.data.jpa.repository.*;
import java.time.Instant; import java.util.*;
public interface WebhookEventRepository extends JpaRepository<WebhookEvent,String> { List<WebhookEvent> findTop100ByMerchantIdOrderByCreatedAtDesc(String merchantId); Optional<WebhookEvent> findByIdAndMerchantId(String id,String merchantId); List<WebhookEvent> findByStatusInAndNextAttemptAtLessThanEqual(Collection<String> statuses, Instant when); }
