package com.relieflink.repos;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.VerificationStatus;

@Repository
public interface PartnerRepo extends JpaRepository<PartnerOrganization, Long>, JpaSpecificationExecutor<PartnerOrganization> {

	Optional<PartnerOrganization> findByUserEmail(String email);

	Optional<PartnerOrganization> findByUserId(Long userId);

	boolean existsByUserId(Long userId);

	List<PartnerOrganization> findByVerificationStatus(VerificationStatus verificationStatus);

	@EntityGraph(attributePaths = { "user", "verifiedBy" })
	Page<PartnerOrganization> findAll(Specification<PartnerOrganization> spec, Pageable pageable);

	@Query("SELECT p FROM PartnerOrganization p JOIN FETCH p.user LEFT JOIN FETCH p.verifiedBy WHERE p.id = :id")
	Optional<PartnerOrganization> findDetailsById(@Param("id") Long id);

	@Query("SELECT p.verificationStatus, COUNT(p) FROM PartnerOrganization p GROUP BY p.verificationStatus")
	List<Object[]> countGroupedByVerificationStatus();

	@Query("SELECT p FROM PartnerOrganization p ORDER BY p.name ASC, p.id ASC")
	List<PartnerOrganization> findAllOrderByNameAsc();
}
