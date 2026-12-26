package com.settlecore.repository;
import com.settlecore.domain.*;
import org.springframework.data.jpa.repository.*;
import java.time.Instant; import java.util.*;
public interface PaymentRepository extends JpaRepository<Payment,String> { Optional<Payment> findByMerchantIdAndIdempotencyKey(String merchantId,String key); Optional<Payment> findByReference(String reference); Optional<Payment> findByIdAndMerchantId(String id,String merchantId); List<Payment> findByMerchantIdOrderByCreatedAtDesc(String merchantId); List<Payment> findByMerchantIdAndStatusOrderByCreatedAtDesc(String merchantId,PaymentStatus status); List<Payment> findByMerchantIdAndStatusIn(String merchantId,Collection<PaymentStatus> statuses); }
