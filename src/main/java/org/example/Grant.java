package org.example;

public record Grant(String company, String street, long amountCents,
                    int fiscalYear, String businessType, int jobs) {
}
