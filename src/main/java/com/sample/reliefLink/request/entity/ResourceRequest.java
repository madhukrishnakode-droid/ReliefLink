package com.sample.reliefLink.request.entity;

import com.sample.reliefLink.offer.enums.ResourceCategory;
import com.sample.reliefLink.request.enums.RequestStatus;
import com.sample.reliefLink.request.enums.RequestUrgency;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "resource_requests",
    indexes = {
        @Index(name = "idx_req_status_category", columnList = "status, category"),
        @Index(name = "idx_req_place", columnList = "place")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResourceRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ResourceCategory category;

    @Column(nullable = false, length = 150)
    private String place;

    @Column(name = "disaster_type", length = 100)
    private String disasterType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RequestUrgency urgency = RequestUrgency.HIGH;

    @Column(length = 1000)
    private String description;

    @Column(name = "required_quantity", nullable = false, precision = 15, scale = 2)
    private BigDecimal requiredQuantity;

    @Column(name = "remaining_quantity", nullable = false, precision = 15, scale = 2)
    private BigDecimal remainingQuantity;

    @Column(nullable = false, length = 50)
    private String unit;

    @Column(name = "needed_by")
    private LocalDateTime neededBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RequestStatus status = RequestStatus.OPEN;

    @Column(name = "created_by_email", nullable = false, length = 255)
    private String createdByEmail;

    @Column(name = "created_by_name", length = 150)
    private String createdByName;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Version
    private Long version;

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
