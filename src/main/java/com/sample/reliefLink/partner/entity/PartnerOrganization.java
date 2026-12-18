package com.sample.reliefLink.partner.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import com.sample.reliefLink.partner.enums.VerificationStatus;

@Entity
@Table(name = "partner_organizations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PartnerOrganization {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private String contactPerson;

    @Column(nullable = false)
    private String phone;

    @Column(nullable = false)
    private String serviceArea;

    @Column(unique = true)
    private String email;

    @Column(length = 500)
    private String rejectionReason;

    private String reviewedBy;
    private LocalDateTime reviewedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VerificationStatus verificationStatus =VerificationStatus.PENDING;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}