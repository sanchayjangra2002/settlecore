package com.settlecore.service;
import com.settlecore.domain.Payment; import org.springframework.stereotype.Service; import java.util.*;
@Service
public class ReconciliationService {
  public record Row(String reference,long amountPaise){}
  public List<Row> parseCsv(String csv){
    List<String> lines=csv.trim().lines().filter(l->!l.isBlank()).toList();
    if(lines.size()<2) throw ApiException.badRequest("validation_error","CSV must have a header and at least one row");
    String[] header=lines.get(0).toLowerCase().split(",");
    int ri=-1,ai=-1;
    for(int i=0;i<header.length;i++){ String h=header[i].trim(); if(h.equals("reference"))ri=i; if(h.equals("amount_paise")||h.equals("amount"))ai=i; }
    if(ri<0||ai<0) throw ApiException.badRequest("validation_error","CSV header must include reference and amount_paise columns");
    List<Row> rows=new ArrayList<>();
    for(int i=1;i<lines.size();i++){
      String[] cols=lines.get(i).split(",");
      try{ rows.add(new Row(cols[ri].trim(),Long.parseLong(cols[ai].trim()))); }
      catch(Exception e){ throw ApiException.badRequest("validation_error","Invalid CSV row "+(i+1)); }
    }
    return rows;
  }
  public Map<String,Object> reconcile(List<Row> rows,List<Payment> payments){
    Map<String,Payment> byRef=new HashMap<>(); payments.forEach(p->byRef.put(p.reference,p));
    Set<String> seen=new HashSet<>();
    List<Map<String,Object>> matched=new ArrayList<>(),mismatched=new ArrayList<>(),missingLedger=new ArrayList<>(),missingSettlement=new ArrayList<>();
    for(Row row:rows){
      seen.add(row.reference()); Payment p=byRef.get(row.reference());
      if(p==null) missingLedger.add(Map.of("reference",row.reference(),"settlement_amount_paise",row.amountPaise()));
      else if(p.amountPaise!=row.amountPaise()) mismatched.add(Map.of("reference",row.reference(),"ledger_amount_paise",p.amountPaise,"settlement_amount_paise",row.amountPaise(),"difference_paise",row.amountPaise()-p.amountPaise));
      else matched.add(Map.of("reference",row.reference(),"amount_paise",row.amountPaise(),"status",p.status.name()));
    }
    for(Payment p:payments) if(!seen.contains(p.reference))
      missingSettlement.add(Map.of("reference",p.reference,"ledger_amount_paise",p.amountPaise,"status",p.status.name()));
    Map<String,Object> summary=new LinkedHashMap<>();
    summary.put("matched",matched.size()); summary.put("amount_mismatched",mismatched.size());
    summary.put("missing_in_ledger",missingLedger.size()); summary.put("missing_in_settlement",missingSettlement.size());
    summary.put("matched_total_paise",matched.stream().mapToLong(m->(Long)m.get("amount_paise")).sum());
    Map<String,Object> out=new LinkedHashMap<>();
    out.put("matched",matched); out.put("amount_mismatched",mismatched);
    out.put("missing_in_ledger",missingLedger); out.put("missing_in_settlement",missingSettlement); out.put("summary",summary);
    return out;
  }
}
