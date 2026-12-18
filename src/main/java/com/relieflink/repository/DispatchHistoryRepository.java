package com.relieflink.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.relieflink.entity.DispatchStatusHistory;

public interface DispatchHistoryRepository
        extends JpaRepository<DispatchStatusHistory, Long> {

    List<DispatchStatusHistory>
        findByDispatchIdOrderByUpdatedAtAsc(
            Long dispatchId
        );

}