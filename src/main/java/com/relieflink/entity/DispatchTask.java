package com.relieflink.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.relieflink.enums.DispatchStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "dispatch_tasks")
@Getter
@Setter
@NoArgsConstructor
public class DispatchTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(
        name = "allocation_id",
        nullable = false,
        unique = true
    )
    private Allocation allocation;

    @ManyToOne(optional = false)
    @JoinColumn(name = "volunteer_id", nullable = false)
    private User volunteer;

    @ManyToOne(optional = false)
    @JoinColumn(name = "assigned_by", nullable = false)
    private User assignedBy;

    @Column(nullable = false)
    private String pickupLocation;

    @Column(nullable = false)
    private String deliveryLocation;

    @Column(nullable = false)
    private LocalDateTime plannedAt;

    private LocalDateTime assignedAt;

    private LocalDateTime acceptedAt;

    private LocalDateTime pickedUpAt;

    private LocalDateTime deliveredAt;

    @Column(precision = 12, scale = 2)
    private BigDecimal pickupQuantity;

    @Column(precision = 12, scale = 2)
    private BigDecimal deliveredQuantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DispatchStatus status;

    @Column(length = 1000)
    private String remarks;

    @Version
    private Long version;
}