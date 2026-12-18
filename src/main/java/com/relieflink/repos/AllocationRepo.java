package com.relieflink.repos;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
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
		"createdBy", "cancelledBy", "dispatchTask", "dispatchTask.deliveryProof"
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

	@Query("SELECT a.need.id, COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "LEFT JOIN a.dispatchTask dt "
		+ "LEFT JOIN dt.deliveryProof dp "
		+ "WHERE (a.status = com.relieflink.models.AllocationStatus.FULFILLED "
		+ "OR (a.status = com.relieflink.models.AllocationStatus.DELIVERED AND dp IS NOT NULL AND dp.confirmedAt IS NOT NULL)) "
		+ "GROUP BY a.need.id")
	List<Object[]> sumVerifiedDeliveredGroupedByNeedId();

	@Query("SELECT a.offer.id, COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "LEFT JOIN a.dispatchTask dt "
		+ "LEFT JOIN dt.deliveryProof dp "
		+ "WHERE (a.status IN ("
		+ "com.relieflink.models.AllocationStatus.RESERVED, "
		+ "com.relieflink.models.AllocationStatus.PROPOSED, "
		+ "com.relieflink.models.AllocationStatus.CONFIRMED, "
		+ "com.relieflink.models.AllocationStatus.DISPATCHED) "
		+ "OR (a.status = com.relieflink.models.AllocationStatus.DELIVERED AND (dp IS NULL OR dp.confirmedAt IS NULL))) "
		+ "GROUP BY a.offer.id")
	List<Object[]> sumActiveReservedGroupedByAllOffers();

	@Query("SELECT a.offer.id, COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "LEFT JOIN a.dispatchTask dt "
		+ "LEFT JOIN dt.deliveryProof dp "
		+ "WHERE a.offer.id IN :offerIds "
		+ "AND (a.status IN ("
		+ "com.relieflink.models.AllocationStatus.RESERVED, "
		+ "com.relieflink.models.AllocationStatus.PROPOSED, "
		+ "com.relieflink.models.AllocationStatus.CONFIRMED, "
		+ "com.relieflink.models.AllocationStatus.DISPATCHED) "
		+ "OR (a.status = com.relieflink.models.AllocationStatus.DELIVERED AND (dp IS NULL OR dp.confirmedAt IS NULL))) "
		+ "GROUP BY a.offer.id")
	List<Object[]> sumActiveReservedGroupedByOfferId(@Param("offerIds") Collection<Long> offerIds);

	@Query("SELECT a.offer.id, COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "LEFT JOIN a.dispatchTask dt "
		+ "LEFT JOIN dt.deliveryProof dp "
		+ "WHERE (a.status = com.relieflink.models.AllocationStatus.FULFILLED "
		+ "OR (a.status = com.relieflink.models.AllocationStatus.DELIVERED AND dp IS NOT NULL AND dp.confirmedAt IS NOT NULL)) "
		+ "GROUP BY a.offer.id")
	List<Object[]> sumVerifiedDeliveredGroupedByAllOffers();

	@Query("SELECT a.offer.id, COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "LEFT JOIN a.dispatchTask dt "
		+ "LEFT JOIN dt.deliveryProof dp "
		+ "WHERE a.offer.id IN :offerIds "
		+ "AND (a.status = com.relieflink.models.AllocationStatus.FULFILLED "
		+ "OR (a.status = com.relieflink.models.AllocationStatus.DELIVERED AND dp IS NOT NULL AND dp.confirmedAt IS NOT NULL)) "
		+ "GROUP BY a.offer.id")
	List<Object[]> sumVerifiedDeliveredGroupedByOfferId(@Param("offerIds") Collection<Long> offerIds);

	@Query("SELECT a.status, COUNT(a) FROM Allocation a GROUP BY a.status")
	List<Object[]> countGroupedByStatus();

	@Query("SELECT a.status, COUNT(a) FROM Allocation a WHERE a.offer.partner.id = :partnerId GROUP BY a.status")
	List<Object[]> countGroupedByStatusForPartner(@Param("partnerId") Long partnerId);

	@Query("SELECT a.need.id, COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "LEFT JOIN a.dispatchTask dt "
		+ "LEFT JOIN dt.deliveryProof dp "
		+ "WHERE (a.status IN ("
		+ "com.relieflink.models.AllocationStatus.RESERVED, "
		+ "com.relieflink.models.AllocationStatus.PROPOSED, "
		+ "com.relieflink.models.AllocationStatus.CONFIRMED, "
		+ "com.relieflink.models.AllocationStatus.DISPATCHED) "
		+ "OR (a.status = com.relieflink.models.AllocationStatus.DELIVERED AND (dp IS NULL OR dp.confirmedAt IS NULL))) "
		+ "GROUP BY a.need.id")
	List<Object[]> sumActiveReservedGroupedByNeedId();

	@Query("SELECT a.need.id, MAX(dp.confirmedAt) FROM Allocation a "
		+ "JOIN a.dispatchTask dt "
		+ "JOIN dt.deliveryProof dp "
		+ "WHERE dp.confirmedAt IS NOT NULL "
		+ "AND (a.status = com.relieflink.models.AllocationStatus.FULFILLED "
		+ "OR a.status = com.relieflink.models.AllocationStatus.DELIVERED) "
		+ "GROUP BY a.need.id")
	List<Object[]> findLatestVerificationDateGroupedByNeedId();

	@Query("SELECT a FROM Allocation a "
		+ "JOIN FETCH a.need n "
		+ "JOIN FETCH a.offer o "
		+ "JOIN FETCH o.partner p "
		+ "LEFT JOIN FETCH a.dispatchTask dt "
		+ "LEFT JOIN FETCH dt.volunteer v "
		+ "LEFT JOIN FETCH dt.deliveryProof dp "
		+ "ORDER BY a.createdAt DESC, a.id DESC")
	List<Allocation> findAllWithDetailsForReports();

	long countByCreatedByIdAndStatusIn(Long createdById, Collection<AllocationStatus> statuses);

	@Query("SELECT COUNT(a) FROM Allocation a WHERE a.offer.partner.user.id = :userId AND a.status IN :statuses")
	long countByOfferPartnerUserIdAndStatusIn(
		@Param("userId") Long userId,
		@Param("statuses") Collection<AllocationStatus> statuses
	);
}
