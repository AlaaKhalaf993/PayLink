package com.paylink.payments;

/** Decides the next payment status for a trigger. */
public final class PaymentStateMachine {

    private PaymentStateMachine() {
    }

    /** Returns the next status, or throws if the transition is not allowed. */
    public static PaymentStatus next(PaymentStatus current, PaymentTrigger trigger) {
        switch (current) {
            case INITIATED:
                if (trigger == PaymentTrigger.HOLD_PLACED) {
                    return PaymentStatus.FUNDS_HELD;
                }
                if (trigger == PaymentTrigger.CHECKS_FAILED) {
                    return PaymentStatus.REJECTED;
                }
                break;
            case FUNDS_HELD:
                if (trigger == PaymentTrigger.REQUEST_SENT) {
                    return PaymentStatus.SENT_TO_BILLER;
                }
                break;
            case SENT_TO_BILLER:
                if (trigger == PaymentTrigger.BILLER_CONFIRMED) {
                    return PaymentStatus.COMPLETED;
                }
                if (trigger == PaymentTrigger.BILLER_REFUSED) {
                    return PaymentStatus.FAILED;
                }
                if (trigger == PaymentTrigger.TIMEOUT) {
                    return PaymentStatus.UNKNOWN;
                }
                break;
            case UNKNOWN:
                if (trigger == PaymentTrigger.BILLER_CONFIRMED) {
                    return PaymentStatus.COMPLETED;
                }
                if (trigger == PaymentTrigger.BILLER_REFUSED) {
                    return PaymentStatus.FAILED;
                }
                break;
            case FAILED:
                if (trigger == PaymentTrigger.HOLD_RELEASED) {
                    return PaymentStatus.REFUNDED;
                }
                break;
            default:
                break;
        }
        throw new IllegalPaymentTransitionException(current, trigger);
    }
}