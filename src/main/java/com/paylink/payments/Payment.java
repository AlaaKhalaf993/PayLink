package com.paylink.payments;

import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.Reference;
import com.paylink.shared.ServiceId;
import java.util.UUID;

/** A payment at one moment of its life cycle. */
public record Payment(
    UUID id,
    UUID accountId,
    BillerId billerId,
    ServiceId serviceId,
    String billerAccountRef,
    String idempotencyKey,
    Reference reference,
    Money amount,
    Money fee,
    PaymentStatus status,
    String failureReason) {

  Payment move(PaymentTrigger trigger) {
    PaymentStatus next = PaymentStateMachine.next(status, trigger);
    return new Payment(id, accountId, billerId, serviceId, billerAccountRef, idempotencyKey,
        reference, amount, fee, next, failureReason);
  }

  Payment because(String reason) {
    return new Payment(id, accountId, billerId, serviceId, billerAccountRef, idempotencyKey,
        reference, amount, fee, status, reason);
  }

  Payment withFee(Money newFee) {
    return new Payment(id, accountId, billerId, serviceId, billerAccountRef, idempotencyKey,
        reference, amount, newFee, status, failureReason);
  }
}
