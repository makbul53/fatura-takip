package com.faturatakip.backend.summary;

import com.faturatakip.backend.bill.Bill;
import com.faturatakip.backend.bill.BillRepository;
import com.faturatakip.backend.summary.SummaryResponse.CategorySummary;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

@Service
public class SummaryService {

    private final BillRepository repository;

    public SummaryService(BillRepository repository) {
        this.repository = repository;
    }

    // Bir kategorinin bir aydaki toplamları
    private record Totals(String unit, BigDecimal amount, BigDecimal consumption) {
    }

    public SummaryResponse monthly(LocalDate period) {
        LocalDate month = period.withDayOfMonth(1);
        LocalDate previousMonth = month.minusMonths(1);

        Map<String, Totals> current = totalsByCategory(repository.findByPeriodOrderByCategoryAsc(month));
        Map<String, Totals> previous = totalsByCategory(repository.findByPeriodOrderByCategoryAsc(previousMonth));

        Set<String> names = new TreeSet<>(current.keySet());
        names.addAll(previous.keySet());

        List<CategorySummary> categories = new ArrayList<>();
        for (String name : names) {
            categories.add(categorySummary(name, current.get(name), previous.get(name)));
        }

        BigDecimal total = sumAmounts(current);
        BigDecimal previousTotal = sumAmounts(previous);

        return new SummaryResponse(
                month,
                previousMonth,
                total,
                previousTotal,
                total.subtract(previousTotal),
                percentChange(total, previousTotal),
                categories);
    }

    private Map<String, Totals> totalsByCategory(List<Bill> bills) {
        Map<String, Totals> result = new HashMap<>();
        for (Bill bill : bills) {
            BigDecimal amount = bill.getAmount();
            BigDecimal consumption = bill.getConsumption();
            String unit = bill.getUnit();

            Totals old = result.get(bill.getCategory());
            if (old != null) {
                amount = old.amount().add(amount);
                consumption = add(old.consumption(), consumption);
                if (unit == null) {
                    unit = old.unit();
                }
            }
            result.put(bill.getCategory(), new Totals(unit, amount, consumption));
        }
        return result;
    }

    private CategorySummary categorySummary(String name, Totals current, Totals previous) {
        BigDecimal amount = current != null ? current.amount() : BigDecimal.ZERO;
        BigDecimal previousAmount = previous != null ? previous.amount() : BigDecimal.ZERO;
        BigDecimal consumption = current != null ? current.consumption() : null;
        BigDecimal previousConsumption = previous != null ? previous.consumption() : null;

        String unit = null;
        if (current != null && current.unit() != null) {
            unit = current.unit();
        } else if (previous != null) {
            unit = previous.unit();
        }

        return new CategorySummary(
                name,
                unit,
                amount,
                previousAmount,
                amount.subtract(previousAmount),
                percentChange(amount, previousAmount),
                consumption,
                previousConsumption,
                unitPrice(amount, consumption),
                unitPrice(previousAmount, previousConsumption));
    }

    private BigDecimal sumAmounts(Map<String, Totals> totals) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Totals t : totals.values()) {
            sum = sum.add(t.amount());
        }
        return sum;
    }

    private static BigDecimal add(BigDecimal a, BigDecimal b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.add(b);
    }

    // Yüzde değişim. Geçen ay 0 ise hesaplanamaz, null döner.
    private static BigDecimal percentChange(BigDecimal current, BigDecimal previous) {
        if (previous == null || previous.signum() == 0) {
            return null;
        }
        return current.subtract(previous)
                .multiply(BigDecimal.valueOf(100))
                .divide(previous, 1, RoundingMode.HALF_UP);
    }

    // Birim fiyat = tutar / tüketim (örn. ₺/kWh)
    private static BigDecimal unitPrice(BigDecimal amount, BigDecimal consumption) {
        if (amount == null || consumption == null || consumption.signum() == 0) {
            return null;
        }
        return amount.divide(consumption, 4, RoundingMode.HALF_UP);
    }
}