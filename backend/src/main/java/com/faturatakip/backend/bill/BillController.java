package com.faturatakip.backend.bill;

import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/bills")
public class BillController {

    private final BillRepository repository;

    public BillController(BillRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<Bill> list(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate period) {
        if (period != null) {
            return repository.findByPeriodOrderByCategoryAsc(period);
        }
        return repository.findAllByOrderByPeriodDescCategoryAsc();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Bill create(@Valid @RequestBody Bill bill) {
        bill.setId(null);
        return repository.save(bill);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        repository.deleteById(id);
    }
}