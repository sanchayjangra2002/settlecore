package com.settlecore.repository;
import com.settlecore.domain.*;
import org.springframework.data.jpa.repository.*;
import java.time.Instant; import java.util.*;
public interface ReconciliationReportRepository extends JpaRepository<ReconciliationReport,String> {}
