package com.relieflink.repos;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.relieflink.models.DeliveryProof;

@Repository
public interface DeliveryProofRepo extends JpaRepository<DeliveryProof, Long> {

	Optional<DeliveryProof> findByDispatchId(Long dispatchId);

	boolean existsByDispatchAllocationIdAndConfirmedAtIsNotNull(Long allocationId);
}
