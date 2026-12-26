package com.settlecore.domain;
import java.util.*;
public enum PaymentStatus {
  created, pending, succeeded, failed, partially_refunded, refunded;
  private static final Map<PaymentStatus,Set<PaymentStatus>> TRANSITIONS = Map.of(
    created, Set.of(pending, failed),
    pending, Set.of(succeeded, failed),
    succeeded, Set.of(partially_refunded, refunded),
    partially_refunded, Set.of(partially_refunded, refunded),
    failed, Set.of(), refunded, Set.of());
  public boolean canTransitionTo(PaymentStatus to){ return TRANSITIONS.get(this).contains(to); }
}
