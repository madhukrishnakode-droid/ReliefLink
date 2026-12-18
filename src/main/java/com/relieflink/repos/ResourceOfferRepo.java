package com.relieflink.repos;

import java.time.LocalDateTime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.relieflink.models.ResourceOffer;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
public interface ResourceOfferRepo
        extends JpaRepository<ResourceOffer, Long> {

    long countByPartnerId(Long partnerId);

    @Query("""
        SELECT COUNT(r)
        FROM ResourceOffer r
        WHERE r.status = 'AVAILABLE'
        AND r.partner.verificationStatus = 'VERIFIED'
        AND r.availableUntil > :now
        AND r.quantity > (
            SELECT COALESCE(SUM(a.allocatedQty), 0)
            FROM Allocation a
            WHERE a.offer = r
            AND a.status IN (
                'RESERVED',
                'DISPATCHED',
                'COMPLETED'
            )
        )
        """)
    long countAvailableOffers(
        @Param("now") LocalDateTime now
    );

    @Query("""
        SELECT COUNT(r)
        FROM ResourceOffer r
        WHERE r.partner.id = :partnerId
        AND r.status = 'AVAILABLE'
        AND r.partner.verificationStatus = 'VERIFIED'
        AND r.availableUntil > :now
        AND r.quantity > (
            SELECT COALESCE(SUM(a.allocatedQty), 0)
            FROM Allocation a
            WHERE a.offer = r
            AND a.status IN (
                'RESERVED',
                'DISPATCHED',
                'COMPLETED'
            )
        )
        """)
    long countAvailablePartnerOffers(
        @Param("partnerId") Long partnerId,
        @Param("now") LocalDateTime now
    );
    
    Page<ResourceOffer> findByPartnerId(
    	    Long partnerId,
    	    Pageable pageable
    	);

    	Page<ResourceOffer> findByPartnerIdAndStatus(
    	    Long partnerId,
    	    String status,
    	    Pageable pageable
    	);

    	List<ResourceOffer>
    	findByPartnerIdAndStatusAndAvailableUntilBetween(
    	    Long partnerId,
    	    String status,
    	    LocalDateTime start,
    	    LocalDateTime end
    	);

    	Page<ResourceOffer> findByStatusAndPartnerVerificationStatus(
    	    String status,
    	    String verificationStatus,
    	    Pageable pageable
    	);
}