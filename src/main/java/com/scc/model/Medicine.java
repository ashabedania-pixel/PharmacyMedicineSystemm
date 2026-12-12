package com.scc.model;

import java.time.LocalDate;

public record Medicine(int id, String name, String category, double price, int stock,
                       String expiryDate, String status) {

    /** True when the expiry date is before today. A medicine with no expiry date never expires. */
    public boolean isExpired() {
        return expiryDate != null && LocalDate.parse(expiryDate).isBefore(LocalDate.now());
    }
}