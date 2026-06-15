package com.paymentorchestrator.repository;

import com.paymentorchestrator.entity.GatewayHealthMetric;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GatewayHealthMetricRepository extends JpaRepository<GatewayHealthMetric, Long> {

    List<GatewayHealthMetric> findByGatewayRouteIdOrderByRecordedAtDesc(Long gatewayRouteId);

    Optional<GatewayHealthMetric> findFirstByGatewayRouteIdOrderByRecordedAtDesc(Long gatewayRouteId);

    Optional<GatewayHealthMetric> findFirstByGatewayRouteIdAndPaymentMethodOrderByRecordedAtDesc(
            Long gatewayRouteId, String paymentMethod);
}
