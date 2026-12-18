package com.relieflink.repos;

import java.util.Collection;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.relieflink.models.Allocation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
public interface AllocationRepo
        extends JpaRepository<Allocation, Long> {

    long countByStatusIn(
        Collection<String> statuses
    );

    long countByOfferPartnerId(
        Long partnerId
    );

    long countByOfferPartnerIdAndStatus(
        Long partnerId,
        String status
    );

    long countByOfferPartnerIdAndStatusIn(
        Long partnerId,
        Collection<String> statuses
    );
    
    Page<Allocation> findByStatus(
    	    String status,
    	    Pageable pageable
    	);

    	Page<Allocation> findByOfferPartnerId(
    	    Long partnerId,
    	    Pageable pageable
    	);
}