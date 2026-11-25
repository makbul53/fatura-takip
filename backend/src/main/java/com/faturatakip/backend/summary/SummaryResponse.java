package com.faturatakip.backend.summary;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SummaryResponse(
        LocalDate period,
        LocalDate previousPeriod,
        BigDecimal total,
        BigDecimal previousTotal,
        BigDecimal difference,
        BigDecimal differencePercent,
        List<CategorySummary> categories) {

    public record CategorySummary(
            String category,
            String unit,
            BigDecimal amount,
            BigDecimal previousAmount,
            BigDecimal difference,
            BigDecimal differencePercent,
            BigDecimal consumption,
            BigDecimal previousConsumption,
            BigDecimal unitPrice,
            BigDecimal previousUnitPrice) {
    }
}