package com.sample.reliefLink.request.entity;

import com.sample.reliefLink.offer.entity.ResourceOffer;
import com.sample.reliefLink.partner.entity.PartnerOrganization;
import com.sample.reliefLink.request.enums.DonationStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "resource_donations",
    indexes = {
        @Index(name = "idx_don_request", columnList = "request_id"),
        @Index(name = "idx_don_partner", columnList = "partner_id"),
        @Index(name = "idx_don_status", columnList = "status")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResourceDonation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id", nullable = false)
    private ResourceRequest request;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "partner_id", nullable = false)
    private PartnerOrganization partner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "offer_id")
    private ResourceOffer offer;

    @Column(name = "donated_quantity", nullable = false, precision = 15, scale = 2)
    private BigDecimal donatedQuantity;

    @Column(nullable = false, length = 50)
    private String unit;

    @Column(length = 500)
    private String notes;

    @Column(name = "volunteer_name", length = 150)
    private String volunteerName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DonationStatus status = DonationStatus.PLEDGED;

    @Column(name = "proof_image_file_name", length = 255)
    private String proofImageFileName;

    @Column(name = "proof_image_content_type", length = 100)
    private String proofImageContentType;

    @Column(name = "proof_image_path", length = 500)
    private String proofImagePath;

    @Column(name = "proof_notes", length = 500)
    private String proofNotes;

    @Column(name = "proof_uploaded_by", length = 255)
    private String proofUploadedBy;

    @Column(name = "proof_uploaded_at")
    private LocalDateTime proofUploadedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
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
