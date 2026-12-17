package com.paylink.payments;

import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.ServiceId;
import java.util.UUID;

/** What the customer asks to pay. */
public record PayCommand(
    UUID accountId,
    BillerId billerId,
    ServiceId serviceId,
    String billerAccountRef,
    Money amount,
    String idempotencyKey) {
}
