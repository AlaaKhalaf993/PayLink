package com.paylink.payments;

import com.paylink.billers.BillerAdapters;
import com.paylink.billers.BillerCallbackListener;
import com.paylink.billers.BillerOutcome;
import com.paylink.shared.Reference;
import java.time.Clock;

/** Runs a payment from the request to the biller's answer. */
public class PaymentService implements BillerCallbackListener {

  public PaymentService(
      IdempotencyService idempotency,
      PaymentRepository payments,
      ServiceRulesPort serviceRules,
      FeePort fees,
      FraudPort fraud,
      WalletPort wallet,
      BillerAdapters billers,
      PaymentEventPublisher events,
      Clock clock) {
  }

  public Payment pay(PayCommand command) {
    throw new UnsupportedOperationException("not implemented yet");
  }

  @Override
  public void onBillerResult(Reference reference, BillerOutcome outcome) {
    throw new UnsupportedOperationException("not implemented yet");
  }
}
