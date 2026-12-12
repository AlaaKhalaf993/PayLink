package com.paylink.reconciliation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
* Stand-in for the payments module until it exposes the reconciliation port.
* Replace this with the real implementation when payments is ready.
*/
@Component
public class StubPaymentsPort implements PaymentsPort {

@Override
public Optional<PaymentView> findByReference(String reference) {
return Optional.empty();
}

@Override
public List<PaymentView> unknownPayments() {
return List.of();
}

@Override
public void resolveUnknown(UUID paymentId, boolean settled) {
// no-op until payments implements this port
}
}