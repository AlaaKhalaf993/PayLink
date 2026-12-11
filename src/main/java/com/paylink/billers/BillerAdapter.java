package com.paylink.billers;

/**
 * The port every biller integration implements. One adapter per biller.
 * Each adapter converts the biller's own protocol into PayLink's common model.
 */
public interface BillerAdapter {

    /**
     * Looks up a bill. Throws BillNotFoundException or BillerUnavailableException
     * when the account does not exist or the biller does not answer (US-08).
     */
    BillInfo inquire(BillInquiry inquiry);

    /**
     * Sends a payment. Never throws for a slow or failing biller: a timeout
     * is answered with BillerOutcome.UNKNOWN.
     */
    BillerOutcome pay(BillerPayment payment);
}
