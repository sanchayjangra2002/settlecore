package com.settlecore.repository;
import com.settlecore.domain.*;
import org.springframework.data.jpa.repository.*;
import java.time.Instant; import java.util.*;
public interface MerchantRepository extends JpaRepository<Merchant,String> { Optional<Merchant> findByEmail(String email); }
