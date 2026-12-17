package com.sample.reliefLink.offer.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sample.reliefLink.offer.entity.ResourceOffer;
import com.sample.reliefLink.offer.enums.OfferStatus;

public interface ResourceOfferRepository
        extends JpaRepository<ResourceOffer, Long> {

    List<ResourceOffer> findByPartner_Id(Long partnerId);

    Optional<ResourceOffer> findByIdAndPartner_Id(
            Long id, Long partnerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT r FROM ResourceOffer r
        WHERE r.id = :id
        AND r.partner.id = :partnerId
        """)
    Optional<ResourceOffer> findForUpdate(
            @Param("id") Long id,
            @Param("partnerId") Long partnerId);
    long countByPartner_Id(Long partnerId);

    long countByPartner_IdAndStatus(
            Long partnerId, OfferStatus status);
}