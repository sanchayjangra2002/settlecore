package com.settlecore.repository;
import com.settlecore.domain.*;
import org.springframework.data.jpa.repository.*;
import java.time.Instant; import java.util.*;
public interface WebhookEndpointRepository extends JpaRepository<WebhookEndpoint,String> { List<WebhookEndpoint> findByMerchantIdOrderByCreatedAtDesc(String merchantId); }
