package com.relieflink.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.relieflink.models.DeliveryProof;

@Repository
public interface DeliveryProofRepo
        extends JpaRepository<DeliveryProof, Long> {

    long countByConfirmedAtIsNotNullAndDispatchStatus(
        String status
    );

    long countByDispatchVolunteerIdAndConfirmedAtIsNotNullAndDispatchStatus(
        Long volunteerId,
        String status
    );
}