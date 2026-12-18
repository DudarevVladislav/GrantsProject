package org.example.model;

public record Grant(String company, String street, long amountCents,
                    int fiscalYear, String businessType, int jobs) {
}
