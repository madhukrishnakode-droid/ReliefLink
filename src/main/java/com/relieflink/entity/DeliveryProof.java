package com.relieflink.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "delivery_proofs")
@Getter
@Setter
@NoArgsConstructor
public class DeliveryProof {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(
        name = "dispatch_id",
        nullable = false,
        unique = true
    )
    private DispatchTask dispatch;

    @ManyToOne(optional = false)
    @JoinColumn(name = "confirmed_by", nullable = false)
    private User confirmedBy;

    @Column(nullable = false,
            precision = 12, scale = 2)
    private BigDecimal receivedQuantity;

    @Column(length = 1000)
    private String acknowledgementNotes;

    @Column(nullable = false)
    private LocalDateTime confirmedAt;
}