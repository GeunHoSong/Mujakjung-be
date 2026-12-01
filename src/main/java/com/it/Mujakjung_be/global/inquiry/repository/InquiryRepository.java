package com.it.Mujakjung_be.global.inquiry.repository;

import com.it.Mujakjung_be.global.inquiry.entity.InquiryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InquiryRepository extends JpaRepository<InquiryEntity, Long> {
    void deleteByEmail(String email);
}
