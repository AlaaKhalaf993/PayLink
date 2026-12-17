package com.paylink.payments.adapter;

import com.paylink.payments.JdbcPaymentRepository;
import com.paylink.payments.Payment;
import com.paylink.payments.PaymentService;
import com.paylink.payments.PaymentStatus;
import com.paylink.reconciliation.PaymentView;
import com.paylink.reconciliation.PaymentsPort;
import com.paylink.shared.Reference;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Gives reconciliation the payments it needs, read straight from the payments tables. */
@Component
@ConditionalOnProperty(name = "paylink.payments.enabled", havingValue = "true")
public class ReconciliationPaymentsAdapter implements PaymentsPort {

  private final JdbcPaymentRepository payments;
  private final PaymentService service;

  public ReconciliationPaymentsAdapter(JdbcPaymentRepository payments, PaymentService service) {
    this.payments = payments;
    this.service = service;
  }

  @Override
  public Optional<PaymentView> findByReference(String reference) {
    return payments.findByReference(new Reference(reference))
            .map(ReconciliationPaymentsAdapter::view);
  }

  @Override
  public List<PaymentView> unknownPayments() {
    return payments.findByStatus(PaymentStatus.UNKNOWN).stream()
            .map(ReconciliationPaymentsAdapter::view)
            .toList();
  }

  @Override
  public void resolveUnknown(UUID paymentId, boolean settled) {
    service.resolveUnknown(paymentId, settled);
  }

  private static PaymentView view(Payment payment) {
    return new PaymentView(payment.id(), payment.status().name(), payment.amount().amount());
  }
}
