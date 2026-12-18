package com.relieflink.repos;

import java.time.LocalDateTime;
import java.util.Collection;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.relieflink.models.AidNeed;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

import com.relieflink.dto.CategoryStatsDTO;
import com.relieflink.dto.AreaStatsDTO;

@Repository
public interface AidNeedRepo
        extends JpaRepository<AidNeed, Long> {

    long countByStatus(String status);

    long countByStatusIn(Collection<String> statuses);

    long countByStatusAndValidUntilAfter(
        String status,
        LocalDateTime time
    );
    
    Page<AidNeed> findByStatus(
    	    String status,
    	    Pageable pageable
    	);

    	Page<AidNeed> findByStatusIn(
    	    Collection<String> statuses,
    	    Pageable pageable
    	);

    	@Query("""
    	    SELECT new com.relieflink.dto.CategoryStatsDTO(
    	        n.category,
    	        COUNT(n),
    	        SUM(CASE WHEN n.status = 'FULFILLED'
    	                 THEN 1L ELSE 0L END)
    	    )
    	    FROM AidNeed n
    	    WHERE n.status IN (
    	        'OPEN',
    	        'PARTIALLY_FULFILLED',
    	        'FULFILLED',
    	        'EXPIRED'
    	    )
    	    GROUP BY n.category
    	    """)
    	List<CategoryStatsDTO> getCategoryStats();

    	@Query("""
    	    SELECT new com.relieflink.dto.AreaStatsDTO(
    	        n.area,
    	        COUNT(n),
    	        SUM(CASE WHEN n.status = 'FULFILLED'
    	                 THEN 1L ELSE 0L END)
    	    )
    	    FROM AidNeed n
    	    WHERE n.status IN (
    	        'OPEN',
    	        'PARTIALLY_FULFILLED',
    	        'FULFILLED',
    	        'EXPIRED'
    	    )
    	    GROUP BY n.area
    	    """)
    	List<AreaStatsDTO> getAreaStats();

    	@Query("""
    	    SELECT COUNT(n)
    	    FROM AidNeed n
    	    WHERE n.status = :status
    	    AND (:area IS NULL OR n.area = :area)
    	    AND (:category IS NULL OR n.category = :category)
    	    AND (:from IS NULL OR n.createdAt >= :from)
    	    AND (:to IS NULL OR n.createdAt < :to)
    	    """)
    	long countFilteredNeeds(
    	    @Param("status") String status,
    	    @Param("area") String area,
    	    @Param("category") String category,
    	    @Param("from") LocalDateTime from,
    	    @Param("to") LocalDateTime to
    	);
}