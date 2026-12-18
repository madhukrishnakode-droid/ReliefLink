package com.sample.reliefLink.partner.entity;

import com.sample.reliefLink.partner.enums.VerificationStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "partner_organizations",
    indexes = {
        @Index(name = "idx_partner_verification_status", columnList = "verification_status"),
        @Index(name = "idx_partner_service_area", columnList = "service_area")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PartnerOrganization {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 60)
    private String type;

    @Column(name = "contact_person", nullable = false, length = 100)
    private String contactPerson;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(name = "service_area", nullable = false, length = 150)
    private String serviceArea;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "registration_number", length = 100)
    private String registrationNumber;

    @Column(length = 1000)
    private String description;

    @Column(length = 255)
    private String website;

    @Column(name = "verification_document_ref", length = 500)
    private String verificationDocumentRef;

    @Column(name = "certificate_number", length = 120)
    private String certificateNumber;

    @Column(name = "certificate_file_name", length = 255)
    private String certificateFileName;

    @Column(name = "certificate_content_type", length = 100)
    private String certificateContentType;

    @Column(name = "certificate_storage_path", length = 500)
    private String certificateStoragePath;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "reviewed_by", length = 255)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 30)
    private VerificationStatus verificationStatus = VerificationStatus.PENDING;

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
