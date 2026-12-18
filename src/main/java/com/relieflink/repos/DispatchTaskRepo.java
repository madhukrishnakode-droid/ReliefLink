package com.relieflink.repos;

import java.time.LocalDateTime;
import java.util.Collection;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.relieflink.models.DispatchTask;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
public interface DispatchTaskRepo
        extends JpaRepository<DispatchTask, Long> {

    long countByStatus(String status);

    long countByPlannedAtBeforeAndStatusIn(
        LocalDateTime time,
        Collection<String> statuses
    );

    long countByVolunteerId(
        Long volunteerId
    );

    long countByVolunteerIdAndStatus(
        Long volunteerId,
        String status
    );

    long countByVolunteerIdAndStatusIn(
        Long volunteerId,
        Collection<String> statuses
    );

    long countByVolunteerIdAndPlannedAtBeforeAndStatusIn(
        Long volunteerId,
        LocalDateTime time,
        Collection<String> statuses
    );
    
    Page<DispatchTask> findByVolunteerId(
    	    Long volunteerId,
    	    Pageable pageable
    	);

    	Page<DispatchTask> findByVolunteerIdAndStatus(
    	    Long volunteerId,
    	    String status,
    	    Pageable pageable
    	);

    	Page<DispatchTask> findByPlannedAtBeforeAndStatusIn(
    	    LocalDateTime time,
    	    Collection<String> statuses,
    	    Pageable pageable
    	);

    	List<DispatchTask> findByPlannedAtBeforeAndStatusIn(
    	    LocalDateTime time,
    	    Collection<String> statuses
    	);

    	List<DispatchTask> findByVolunteerIdAndStatus(
    	    Long volunteerId,
    	    String status
    	);
    	
}