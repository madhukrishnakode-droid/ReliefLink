package com.relieflink.repos;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;

import jakarta.persistence.LockModeType;

@Repository
public interface AllocationRepo extends JpaRepository<Allocation, Long>, JpaSpecificationExecutor<Allocation> {

	boolean existsByNeedIdAndStatusIn(Long needId, Collection<AllocationStatus> statuses);

	boolean existsByOfferIdAndStatusIn(Long offerId, Collection<AllocationStatus> statuses);

	Optional<Allocation> findByRequestId(String requestId);

	@Override
	@EntityGraph(attributePaths = {
		"need", "need.createdBy",
		"offer", "offer.partner", "offer.partner.user",
		"createdBy", "cancelledBy", "dispatchTask"
	})
	Page<Allocation> findAll(Specification<Allocation> spec, Pageable pageable);

	@Query("SELECT a FROM Allocation a "
		+ "JOIN FETCH a.need n JOIN FETCH n.createdBy "
		+ "JOIN FETCH a.offer o JOIN FETCH o.partner p JOIN FETCH p.user "
		+ "JOIN FETCH a.createdBy "
		+ "LEFT JOIN FETCH a.cancelledBy "
		+ "LEFT JOIN FETCH a.dispatchTask dt "
		+ "LEFT JOIN FETCH dt.deliveryProof "
		+ "WHERE a.id = :id")
	Optional<Allocation> findDetailsById(@Param("id") Long id);

	@Query("SELECT a FROM Allocation a "
		+ "JOIN FETCH a.need n JOIN FETCH n.createdBy "
		+ "JOIN FETCH a.offer o JOIN FETCH o.partner p JOIN FETCH p.user "
		+ "JOIN FETCH a.createdBy "
		+ "LEFT JOIN FETCH a.cancelledBy "
		+ "LEFT JOIN FETCH a.dispatchTask dt "
		+ "LEFT JOIN FETCH dt.deliveryProof "
		+ "WHERE a.id = :id AND p.id = :partnerId")
	Optional<Allocation> findOwnedDetailsById(@Param("id") Long id, @Param("partnerId") Long partnerId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT a FROM Allocation a "
		+ "JOIN FETCH a.need n "
		+ "JOIN FETCH a.offer o JOIN FETCH o.partner "
		+ "LEFT JOIN FETCH a.dispatchTask "
		+ "WHERE a.id = :id")
	Optional<Allocation> findByIdForUpdate(@Param("id") Long id);

	@Query("SELECT COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "LEFT JOIN a.dispatchTask dt "
		+ "LEFT JOIN dt.deliveryProof dp "
		+ "WHERE a.need.id = :needId "
		+ "AND (a.status IN ("
		+ "com.relieflink.models.AllocationStatus.RESERVED, "
		+ "com.relieflink.models.AllocationStatus.PROPOSED, "
		+ "com.relieflink.models.AllocationStatus.CONFIRMED, "
		+ "com.relieflink.models.AllocationStatus.DISPATCHED) "
		+ "OR (a.status = com.relieflink.models.AllocationStatus.DELIVERED AND (dp IS NULL OR dp.confirmedAt IS NULL)))")
	BigDecimal sumActiveReservedQuantityByNeedId(@Param("needId") Long needId);

	@Query("SELECT COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "LEFT JOIN a.dispatchTask dt "
		+ "LEFT JOIN dt.deliveryProof dp "
		+ "WHERE a.need.id = :needId "
		+ "AND (a.status = com.relieflink.models.AllocationStatus.FULFILLED "
		+ "OR (a.status = com.relieflink.models.AllocationStatus.DELIVERED AND dp IS NOT NULL AND dp.confirmedAt IS NOT NULL))")
	BigDecimal sumVerifiedDeliveredQuantityByNeedId(@Param("needId") Long needId);

	@Query("SELECT COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "LEFT JOIN a.dispatchTask dt "
		+ "LEFT JOIN dt.deliveryProof dp "
		+ "WHERE a.offer.id = :offerId "
		+ "AND (a.status IN ("
		+ "com.relieflink.models.AllocationStatus.RESERVED, "
		+ "com.relieflink.models.AllocationStatus.PROPOSED, "
		+ "com.relieflink.models.AllocationStatus.CONFIRMED, "
		+ "com.relieflink.models.AllocationStatus.DISPATCHED) "
		+ "OR (a.status = com.relieflink.models.AllocationStatus.DELIVERED AND (dp IS NULL OR dp.confirmedAt IS NULL)))")
	BigDecimal sumActiveReservedQuantityByOfferId(@Param("offerId") Long offerId);

	@Query("SELECT COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "LEFT JOIN a.dispatchTask dt "
		+ "LEFT JOIN dt.deliveryProof dp "
		+ "WHERE a.offer.id = :offerId "
		+ "AND (a.status = com.relieflink.models.AllocationStatus.FULFILLED "
		+ "OR (a.status = com.relieflink.models.AllocationStatus.DELIVERED AND dp IS NOT NULL AND dp.confirmedAt IS NOT NULL))")
	BigDecimal sumVerifiedDeliveredQuantityByOfferId(@Param("offerId") Long offerId);

	@Query("SELECT COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "WHERE a.need.id = :needId AND a.status <> com.relieflink.models.AllocationStatus.CANCELLED")
	BigDecimal sumActiveAllocatedQuantityByNeedId(@Param("needId") Long needId);

	@Query("SELECT COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "WHERE a.offer.id = :offerId "
		+ "AND a.status IN (com.relieflink.models.AllocationStatus.RESERVED, "
		+ "com.relieflink.models.AllocationStatus.PROPOSED, "
		+ "com.relieflink.models.AllocationStatus.CONFIRMED, "
		+ "com.relieflink.models.AllocationStatus.DISPATCHED)")
	BigDecimal sumReservedQuantityByOfferId(@Param("offerId") Long offerId);

	@Query("SELECT COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "WHERE a.offer.id = :offerId AND a.status = com.relieflink.models.AllocationStatus.FULFILLED")
	BigDecimal sumDeliveredQuantityByOfferId(@Param("offerId") Long offerId);
}
