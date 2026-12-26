package com.settlecore.repository;
import com.settlecore.domain.*;
import org.springframework.data.jpa.repository.*;
import java.time.Instant; import java.util.*;
public interface LedgerEntryRepository extends JpaRepository<LedgerEntry,String> {
  List<LedgerEntry> findByPaymentIdOrderByCreatedAtAsc(String paymentId);
  List<LedgerEntry> findTop200ByMerchantIdOrderByCreatedAtDesc(String merchantId);
  @Query("select coalesce(sum(e.creditPaise-e.debitPaise),0) from LedgerEntry e where e.merchantId=:merchantId and e.account='merchant_balance'")
  long merchantBalance(@org.springframework.data.repository.query.Param("merchantId") String merchantId);
}
