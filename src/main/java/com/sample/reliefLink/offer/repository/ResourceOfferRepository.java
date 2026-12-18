package com.sample.reliefLink.offer.repository;

import com.sample.reliefLink.offer.entity.ResourceOffer;
import com.sample.reliefLink.offer.enums.OfferStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ResourceOfferRepository
        extends JpaRepository<ResourceOffer, Long>, JpaSpecificationExecutor<ResourceOffer> {

    List<ResourceOffer> findByPartner_Id(Long partnerId);

    Optional<ResourceOffer> findByIdAndPartner_Id(Long id, Long partnerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT r FROM ResourceOffer r
        WHERE r.id = :id
          AND r.partner.id = :partnerId
        """)
    Optional<ResourceOffer> findForUpdate(
            @Param("id") Long id,
            @Param("partnerId") Long partnerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ResourceOffer r WHERE r.id = :id")
    Optional<ResourceOffer> findByIdForAllocation(@Param("id") Long id);

    long countByPartner_Id(Long partnerId);

    long countByPartner_IdAndStatus(Long partnerId, OfferStatus status);

    @Query("""
        SELECT COUNT(r) FROM ResourceOffer r
        WHERE r.partner.id = :partnerId
          AND r.status = :status
          AND r.availableUntil > :now
        """)
    long countUnexpiredByPartnerAndStatus(
            @Param("partnerId") Long partnerId,
            @Param("status") OfferStatus status,
            @Param("now") LocalDateTime now);

    @Query("""
        SELECT COUNT(r) FROM ResourceOffer r
        WHERE r.partner.id = :partnerId
          AND (r.status = com.sample.reliefLink.offer.enums.OfferStatus.EXPIRED
               OR (r.status IN (
                       com.sample.reliefLink.offer.enums.OfferStatus.AVAILABLE,
                       com.sample.reliefLink.offer.enums.OfferStatus.PARTIALLY_ALLOCATED)
                   AND r.availableUntil <= :now))
        """)
    long countEffectiveExpiredByPartner(
            @Param("partnerId") Long partnerId,
            @Param("now") LocalDateTime now);

    List<ResourceOffer> findTop5ByPartner_IdOrderByCreatedAtDesc(Long partnerId);

    @Query("""
        SELECT r FROM ResourceOffer r
        WHERE r.partner.id = :partnerId
          AND r.status IN (
              com.sample.reliefLink.offer.enums.OfferStatus.AVAILABLE,
              com.sample.reliefLink.offer.enums.OfferStatus.PARTIALLY_ALLOCATED)
          AND r.availableUntil > :now
          AND r.availableUntil <= :windowEnd
        ORDER BY r.availableUntil ASC
        """)
    List<ResourceOffer> findUpcomingExpirations(
            @Param("partnerId") Long partnerId,
            @Param("now") LocalDateTime now,
            @Param("windowEnd") LocalDateTime windowEnd);

    @Query("""
        SELECT r FROM ResourceOffer r
        WHERE r.status IN (
              com.sample.reliefLink.offer.enums.OfferStatus.AVAILABLE,
              com.sample.reliefLink.offer.enums.OfferStatus.PARTIALLY_ALLOCATED)
          AND r.availableUntil <= :now
        """)
    List<ResourceOffer> findExpiredCandidateOffers(@Param("now") LocalDateTime now);
}
