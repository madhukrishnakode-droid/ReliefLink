package com.relieflink.models;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;

@Entity
@Table(name = "resource_offer")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResourceOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "partner_id", nullable = false)
    private PartnerOrganization partner;

    @NotBlank
    private String category;

    @NotBlank
    private String resourceName;

    @NotNull
    @Positive
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal quantity;

    @NotBlank
    private String unit;

    @NotBlank
    private String area;

    @Column(length = 1000)
    private String description;

    @NotNull
    private LocalDateTime availableFrom;

    @NotNull
    private LocalDateTime availableUntil;

    @Column(nullable = false)
    private String status = "AVAILABLE";

    @Version
    private Long version;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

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