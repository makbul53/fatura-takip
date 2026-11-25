package com.faturatakip.backend.bill;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface BillRepository extends JpaRepository<Bill, Long> {

    List<Bill> findByPeriodOrderByCategoryAsc(LocalDate period);

    List<Bill> findAllByOrderByPeriodDescCategoryAsc();
}