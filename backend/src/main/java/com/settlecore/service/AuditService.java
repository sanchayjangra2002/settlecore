package com.settlecore.service;
import com.settlecore.domain.AuditLog; import com.settlecore.repository.AuditLogRepository;
import org.springframework.stereotype.Service; import java.time.Instant; import java.util.UUID;
@Service
public class AuditService {
  private final AuditLogRepository repo; public AuditService(AuditLogRepository repo){this.repo=repo;}
  public void log(String merchantId,String actor,String action,String entity,String entityId,String details){
    AuditLog a=new AuditLog(); a.id="aud_"+UUID.randomUUID().toString().substring(0,12);
    a.merchantId=merchantId; a.actor=actor; a.action=action; a.entity=entity; a.entityId=entityId;
    a.details=details; a.createdAt=Instant.now(); repo.save(a);
  }
}
