package com.school.management.demo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.time.LocalDate;

public interface DemoEnquiryRepository extends JpaRepository<DemoEnquiry,String>, JpaSpecificationExecutor<DemoEnquiry> {
    boolean existsByEmailAndDateAndTime(String email, LocalDate date, String time);
    long countByStatus(String status);
}
