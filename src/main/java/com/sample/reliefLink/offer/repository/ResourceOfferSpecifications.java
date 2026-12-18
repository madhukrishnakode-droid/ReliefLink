package com.sample.reliefLink.offer.repository;

import com.sample.reliefLink.offer.entity.ResourceOffer;
import com.sample.reliefLink.offer.enums.OfferStatus;
import com.sample.reliefLink.offer.enums.ResourceCategory;
import com.sample.reliefLink.partner.enums.VerificationStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class ResourceOfferSpecifications {

    private ResourceOfferSpecifications() {
    }

    public static Specification<ResourceOffer> forPartnerSearch(
            Long partnerId,
            ResourceCategory category,
            OfferStatus status,
            String area,
            String keyword,
            LocalDateTime availableFrom,
            LocalDateTime availableUntil,
            LocalDateTime now) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("partner").get("id"), partnerId));

            if (category != null) {
                predicates.add(cb.equal(root.get("category"), category));
            }

            if (status != null) {
                if (status == OfferStatus.EXPIRED) {
                    Predicate explicitExpired = cb.equal(root.get("status"), OfferStatus.EXPIRED);
                    Predicate elapsedOffer = cb.and(
                            root.get("status").in(OfferStatus.AVAILABLE, OfferStatus.PARTIALLY_ALLOCATED),
                            cb.lessThanOrEqualTo(root.get("availableUntil"), now));
                    predicates.add(cb.or(explicitExpired, elapsedOffer));
                } else if (status == OfferStatus.AVAILABLE || status == OfferStatus.PARTIALLY_ALLOCATED) {
                    predicates.add(cb.equal(root.get("status"), status));
                    predicates.add(cb.greaterThan(root.get("availableUntil"), now));
                } else {
                    predicates.add(cb.equal(root.get("status"), status));
                }
            }

            if (area != null && !area.isBlank()) {
                String pattern = "%" + area.trim().toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(root.get("area")), pattern));
            }

            if (keyword != null && !keyword.isBlank()) {
                String pattern = "%" + keyword.trim().toLowerCase() + "%";
                Predicate titleMatch = cb.like(cb.lower(cb.coalesce(root.get("title"), "")), pattern);
                Predicate descMatch = cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern);
                Predicate areaMatch = cb.like(cb.lower(root.get("area")), pattern);
                Predicate unitMatch = cb.like(cb.lower(root.get("unit")), pattern);
                Predicate categoryMatch = cb.like(cb.lower(root.get("category").as(String.class)), pattern);
                predicates.add(cb.or(titleMatch, descMatch, areaMatch, unitMatch, categoryMatch));
            }

            if (availableFrom != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("availableFrom"), availableFrom));
            }

            if (availableUntil != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("availableUntil"), availableUntil));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<ResourceOffer> eligibleForCoordinator(
            ResourceCategory category,
            String area,
            String keyword,
            LocalDateTime now) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("partner").get("verificationStatus"), VerificationStatus.VERIFIED));
            predicates.add(root.get("status").in(OfferStatus.AVAILABLE, OfferStatus.PARTIALLY_ALLOCATED));
            predicates.add(cb.greaterThan(root.get("availableQuantity"), BigDecimal.ZERO));
            predicates.add(cb.lessThanOrEqualTo(root.get("availableFrom"), now));
            predicates.add(cb.greaterThan(root.get("availableUntil"), now));

            if (category != null) {
                predicates.add(cb.equal(root.get("category"), category));
            }
            if (area != null && !area.isBlank()) {
                String pattern = "%" + area.trim().toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(root.get("area")), pattern));
            }
            if (keyword != null && !keyword.isBlank()) {
                String pattern = "%" + keyword.trim().toLowerCase() + "%";
                Predicate titleMatch = cb.like(cb.lower(cb.coalesce(root.get("title"), "")), pattern);
                Predicate descMatch = cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern);
                Predicate areaMatch = cb.like(cb.lower(root.get("area")), pattern);
                Predicate categoryMatch = cb.like(cb.lower(root.get("category").as(String.class)), pattern);
                predicates.add(cb.or(titleMatch, descMatch, areaMatch, categoryMatch));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
