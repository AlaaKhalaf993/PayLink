package com.paylink.payments;

import com.paylink.shared.Money;
import com.paylink.shared.Reference;
import java.util.UUID;

/** A payment at one moment of its life cycle. */
public record Payment(
    UUID id,
    UUID accountId,
    Reference reference,
    Money amount,
    Money fee,
    PaymentStatus status,
    String failureReason) {

  Payment move(PaymentTrigger trigger) {
    PaymentStatus next = PaymentStateMachine.next(status, trigger);
    return new Payment(id, accountId, reference, amount, fee, next, failureReason);
  }

  Payment because(String reason) {
    return new Payment(id, accountId, reference, amount, fee, status, reason);
  }

  Payment withFee(Money newFee) {
    return new Payment(id, accountId, reference, amount, newFee, status, failureReason);
  }
}
