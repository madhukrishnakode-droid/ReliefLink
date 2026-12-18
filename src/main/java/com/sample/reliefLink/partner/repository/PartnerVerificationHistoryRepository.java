package com.sample.reliefLink.partner.repository;

import com.sample.reliefLink.partner.entity.PartnerVerificationHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PartnerVerificationHistoryRepository extends JpaRepository<PartnerVerificationHistory, Long> {
    List<PartnerVerificationHistory> findByPartner_IdOrderByReviewedAtDesc(Long partnerId);
}
