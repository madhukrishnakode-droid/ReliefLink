package com.relieflink.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.relieflink.entity.DispatchTask;
import com.relieflink.enums.DispatchStatus;

public interface DispatchTaskRepository
        extends JpaRepository<DispatchTask, Long> {

    Page<DispatchTask> findByVolunteerId(
        Long volunteerId,
        Pageable pageable
    );

    Page<DispatchTask> findByVolunteerIdAndStatus(
        Long volunteerId,
        DispatchStatus status,
        Pageable pageable
    );

    Page<DispatchTask> findByAssignedById(
        Long assignedById,
        Pageable pageable
    );

    boolean existsByAllocationId(Long allocationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DispatchTask d WHERE d.id = :id")
    Optional<DispatchTask> findByIdForUpdate(
        @Param("id") Long id
    );
}