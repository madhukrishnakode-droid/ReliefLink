package com.relieflink.repos;

import java.time.LocalDateTime;
import java.util.Collection;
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

import com.relieflink.models.OfferStatus;
import com.relieflink.models.ResourceOffer;

@Repository
public interface ResourceOfferRepo extends JpaRepository<ResourceOffer, Long>, JpaSpecificationExecutor<ResourceOffer> {

	List<ResourceOffer> findByPartnerId(Long partnerId);

	Optional<ResourceOffer> findByIdAndPartnerId(Long id, Long partnerId);

	List<ResourceOffer> findByStatus(OfferStatus status);

	List<ResourceOffer> findByCategory(String category);

	List<ResourceOffer> findByAreaContainingIgnoreCase(String area);

	List<ResourceOffer> findByStatusInAndAvailableUntilLessThanEqual(
		Collection<OfferStatus> statuses,
		LocalDateTime cutoff
	);

	@EntityGraph(attributePaths = { "partner", "partner.user" })
	Page<ResourceOffer> findAll(Specification<ResourceOffer> spec, Pageable pageable);

	@Query("SELECT o FROM ResourceOffer o JOIN FETCH o.partner p JOIN FETCH p.user WHERE o.id = :id")
	Optional<ResourceOffer> findDetailsById(@Param("id") Long id);

	@Query("SELECT o FROM ResourceOffer o JOIN FETCH o.partner p WHERE o.id = :id AND p.id = :partnerId")
	Optional<ResourceOffer> findOwnedDetailsById(@Param("id") Long id, @Param("partnerId") Long partnerId);
}
