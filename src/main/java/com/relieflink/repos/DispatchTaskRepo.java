package com.relieflink.repos;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.relieflink.models.DispatchTask;

@Repository
public interface DispatchTaskRepo extends JpaRepository<DispatchTask, Long> {

	Optional<DispatchTask> findByAllocationId(Long allocationId);
}
