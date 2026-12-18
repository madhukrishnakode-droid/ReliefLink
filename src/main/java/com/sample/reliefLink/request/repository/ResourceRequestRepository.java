package com.sample.reliefLink.request.repository;

import com.sample.reliefLink.offer.enums.ResourceCategory;
import com.sample.reliefLink.request.entity.ResourceRequest;
import com.sample.reliefLink.request.enums.RequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ResourceRequestRepository extends JpaRepository<ResourceRequest, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ResourceRequest r WHERE r.id = :id")
    Optional<ResourceRequest> findByIdForUpdate(@Param("id") Long id);

    @Query("""
        SELECT r FROM ResourceRequest r
        WHERE r.status IN (
            com.sample.reliefLink.request.enums.RequestStatus.OPEN,
            com.sample.reliefLink.request.enums.RequestStatus.PARTIALLY_FULFILLED)
          AND r.remainingQuantity > 0
          AND (:category IS NULL OR r.category = :category)
          AND (:place IS NULL OR LOWER(r.place) LIKE LOWER(CONCAT('%', :place, '%')))
        ORDER BY r.createdAt DESC
        """)
    List<ResourceRequest> findOpenRequests(
            @Param("category") ResourceCategory category,
            @Param("place") String place);

    @Query("""
        SELECT r FROM ResourceRequest r
        WHERE (:status IS NULL OR r.status = :status)
          AND (:category IS NULL OR r.category = :category)
          AND (:place IS NULL OR LOWER(r.place) LIKE LOWER(CONCAT('%', :place, '%')))
        ORDER BY r.createdAt DESC
        """)
    List<ResourceRequest> findAllFiltered(
            @Param("status") RequestStatus status,
            @Param("category") ResourceCategory category,
            @Param("place") String place);
}
