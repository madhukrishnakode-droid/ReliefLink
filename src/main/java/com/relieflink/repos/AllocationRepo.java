package com.relieflink.repos;

import java.math.BigDecimal;
import java.util.Collection;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;

@Repository
public interface AllocationRepo extends JpaRepository<Allocation, Long> {

	boolean existsByNeedIdAndStatusIn(Long needId, Collection<AllocationStatus> statuses);

	boolean existsByOfferIdAndStatusIn(Long offerId, Collection<AllocationStatus> statuses);

	@Query("SELECT COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "WHERE a.need.id = :needId AND a.status <> com.relieflink.models.AllocationStatus.CANCELLED")
	BigDecimal sumActiveAllocatedQuantityByNeedId(@Param("needId") Long needId);

	@Query("SELECT COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "WHERE a.offer.id = :offerId "
		+ "AND a.status IN (com.relieflink.models.AllocationStatus.PROPOSED, "
		+ "com.relieflink.models.AllocationStatus.CONFIRMED, "
		+ "com.relieflink.models.AllocationStatus.DISPATCHED)")
	BigDecimal sumReservedQuantityByOfferId(@Param("offerId") Long offerId);

	@Query("SELECT COALESCE(SUM(a.allocatedQty), 0) FROM Allocation a "
		+ "WHERE a.offer.id = :offerId AND a.status = com.relieflink.models.AllocationStatus.DELIVERED")
	BigDecimal sumDeliveredQuantityByOfferId(@Param("offerId") Long offerId);
}
