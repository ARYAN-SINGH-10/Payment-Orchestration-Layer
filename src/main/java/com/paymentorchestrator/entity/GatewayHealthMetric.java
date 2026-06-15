package com.paymentorchestrator.entity;

import com.paymentorchestrator.circuitbreaker.CircuitBreakerState;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "gateway_health_metrics")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GatewayHealthMetric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "gateway_route_id", nullable = false)
    private GatewayRoute gatewayRoute;

    @Column(nullable = false)
    private String paymentMethod;

    @Column(nullable = false)
    private Long latencyMs;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal successRate;

    @Column(nullable = false)
    private Integer successCount;

    @Column(nullable = false)
    private Integer failureCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CircuitBreakerState circuitBreakerState;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GatewayHealthStatus status;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(nullable = false)
    private Instant recordedAt;
}
