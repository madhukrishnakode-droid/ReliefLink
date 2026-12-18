package com.relieflink.entity;

import java.time.LocalDateTime;

import com.relieflink.enums.DispatchStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "dispatch_status_history")
@Getter
@Setter
@NoArgsConstructor
public class DispatchStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "dispatch_id", nullable = false)
    private DispatchTask dispatch;

    @ManyToOne(optional = false)
    @JoinColumn(name = "updated_by", nullable = false)
    private User updatedBy;

    @Enumerated(EnumType.STRING)
    private DispatchStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DispatchStatus newStatus;

    @Column(length = 1000)
    private String remarks;

    @Column(nullable = false)
    private LocalDateTime updatedAt;
}