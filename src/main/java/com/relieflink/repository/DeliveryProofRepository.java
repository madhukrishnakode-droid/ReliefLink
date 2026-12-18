package com.relieflink.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.relieflink.entity.DeliveryProof;

public interface DeliveryProofRepository
        extends JpaRepository<DeliveryProof, Long> {

    boolean existsByDispatchId(Long dispatchId);

}