package com.sample.reliefLink.partner.repository;

import com.sample.reliefLink.partner.entity.PartnerOrganization;
import com.sample.reliefLink.partner.enums.VerificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PartnerRepository extends JpaRepository<PartnerOrganization, Long> {
    Optional<PartnerOrganization> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    long countByVerificationStatus(VerificationStatus status);

    @Query("""
        SELECT p FROM PartnerOrganization p
        WHERE (:status IS NULL OR p.verificationStatus = :status)
          AND (:search IS NULL
               OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(p.serviceArea) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(p.email) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY p.createdAt DESC
        """)
    List<PartnerOrganization> searchPartners(
            @Param("status") VerificationStatus status,
            @Param("search") String search);
}
