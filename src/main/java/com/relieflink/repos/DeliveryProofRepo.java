package com.relieflink.repos;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.relieflink.models.DeliveryProof;

import jakarta.persistence.LockModeType;

@Repository
public interface DeliveryProofRepo extends JpaRepository<DeliveryProof, Long>, JpaSpecificationExecutor<DeliveryProof> {

	Optional<DeliveryProof> findByDispatchId(Long dispatchId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT p FROM DeliveryProof p JOIN FETCH p.dispatch d WHERE d.id = :dispatchId")
	Optional<DeliveryProof> findByDispatchIdForUpdate(@Param("dispatchId") Long dispatchId);

	boolean existsByDispatchAllocationIdAndConfirmedAtIsNotNull(Long allocationId);
}
