package com.paylink.catalog;

import java.util.List;
import java.util.Optional;

/**
 * Holds the billers PayLink can pay.
 */
public class BillerCatalog {

    private final List<Biller> billers;

    public BillerCatalog(List<Biller> billers) {
        this.billers = List.copyOf(billers);
    }

    public Optional<Biller> findBiller(String code) {
        return billers.stream()
                .filter(biller -> biller.code().equals(code))
                .findFirst();
    }
    
    public Optional<Biller> findActiveBiller(String code) {
        return findBiller(code).filter(Biller::active);
    }
}
