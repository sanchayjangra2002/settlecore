package com.settlecore.repository;
import com.settlecore.domain.*;
import org.springframework.data.jpa.repository.*;
import java.time.Instant; import java.util.*;
public interface RefundRepository extends JpaRepository<Refund,String> { List<Refund> findByPaymentIdOrderByCreatedAtDesc(String paymentId); }
