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
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.relieflink.models.OfferStatus;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.VerificationStatus;

import jakarta.persistence.LockModeType;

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

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT o FROM ResourceOffer o JOIN FETCH o.partner p JOIN FETCH p.user WHERE o.id = :id")
	Optional<ResourceOffer> findByIdForUpdate(@Param("id") Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT o FROM ResourceOffer o JOIN FETCH o.partner p WHERE o.id = :id AND p.id = :partnerId")
	Optional<ResourceOffer> findOwnedByIdForUpdate(@Param("id") Long id, @Param("partnerId") Long partnerId);

	@Query("SELECT o FROM ResourceOffer o JOIN FETCH o.partner p JOIN FETCH p.user "
		+ "WHERE o.category = :category AND o.unit = :unit "
		+ "AND p.verificationStatus = :verificationStatus "
		+ "AND o.status IN :statuses "
		+ "AND o.availableFrom <= :now AND o.availableUntil > :now")
	List<ResourceOffer> findCompatibleEligibleOffers(
		@Param("category") String category,
		@Param("unit") String unit,
		@Param("verificationStatus") VerificationStatus verificationStatus,
		@Param("statuses") Collection<OfferStatus> statuses,
		@Param("now") LocalDateTime now
	);

	@Query("SELECT o.id, o.status, o.quantity, o.availableFrom, o.availableUntil, p.verificationStatus "
		+ "FROM ResourceOffer o JOIN o.partner p")
	List<Object[]> findDashboardOfferProjections();

	@Query("SELECT o FROM ResourceOffer o WHERE o.partner.id = :partnerId ORDER BY o.createdAt DESC, o.id DESC")
	List<ResourceOffer> findAllByPartnerIdOrderByCreatedAtDesc(@Param("partnerId") Long partnerId);

	@Query("SELECT o FROM ResourceOffer o JOIN FETCH o.partner p ORDER BY o.createdAt DESC, o.id DESC")
	List<ResourceOffer> findAllWithPartnerForReports();

	@Query("SELECT o FROM ResourceOffer o JOIN FETCH o.partner p JOIN FETCH p.user u "
		+ "WHERE o.status IN :statuses AND o.availableUntil > :now AND o.availableUntil <= :cutoff "
		+ "ORDER BY o.availableUntil ASC, o.id ASC")
	List<ResourceOffer> findExpiringSoonOffers(
		@Param("statuses") Collection<OfferStatus> statuses,
		@Param("now") LocalDateTime now,
		@Param("cutoff") LocalDateTime cutoff,
		Pageable pageable
	);
}
