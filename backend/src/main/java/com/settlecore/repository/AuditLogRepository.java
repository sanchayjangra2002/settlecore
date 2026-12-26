package com.settlecore.repository;
import com.settlecore.domain.*;
import org.springframework.data.jpa.repository.*;
import java.time.Instant; import java.util.*;
public interface AuditLogRepository extends JpaRepository<AuditLog,String> { List<AuditLog> findTop200ByMerchantIdOrderByCreatedAtDesc(String merchantId); List<AuditLog> findByEntityAndEntityIdOrderByCreatedAtAsc(String entity,String entityId); }
