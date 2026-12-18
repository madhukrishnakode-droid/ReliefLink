package com.relieflink.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.relieflink.entity.Allocation;

public interface AllocationRepository
        extends JpaRepository<Allocation, Long> {

}