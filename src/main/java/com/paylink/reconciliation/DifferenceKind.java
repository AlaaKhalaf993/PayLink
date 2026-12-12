package com.paylink.reconciliation;

/** The three difference types the ER allows. */
public enum DifferenceKind {
SETTLED_BUT_FAILED,
UNKNOWN_NOT_IN_FILE,
AMOUNT_MISMATCH
}