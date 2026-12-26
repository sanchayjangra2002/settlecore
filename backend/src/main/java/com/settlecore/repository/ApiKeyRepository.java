package com.settlecore.repository;
import com.settlecore.domain.*;
import org.springframework.data.jpa.repository.*;
import java.time.Instant; import java.util.*;
public interface ApiKeyRepository extends JpaRepository<ApiKey,String> { Optional<ApiKey> findByKeyHash(String keyHash); List<ApiKey> findByMerchantIdOrderByCreatedAtDesc(String merchantId); }
