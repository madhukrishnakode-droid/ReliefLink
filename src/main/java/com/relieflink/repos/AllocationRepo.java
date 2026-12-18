package com.relieflink.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.relieflink.models.Allocation;

@Repository
public interface AllocationRepo extends JpaRepository<Allocation, Long> {

}
