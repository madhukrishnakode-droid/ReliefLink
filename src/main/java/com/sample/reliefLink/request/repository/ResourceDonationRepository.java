package com.sample.reliefLink.request.repository;

import com.sample.reliefLink.request.entity.ResourceDonation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ResourceDonationRepository extends JpaRepository<ResourceDonation, Long> {
    List<ResourceDonation> findByPartner_IdOrderByCreatedAtDesc(Long partnerId);
    List<ResourceDonation> findByRequest_IdOrderByCreatedAtDesc(Long requestId);
    List<ResourceDonation> findAllByOrderByCreatedAtDesc();
}
