package com.paymentorchestrator.repository;

import com.paymentorchestrator.entity.GatewayRoute;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GatewayRouteRepository extends JpaRepository<GatewayRoute, Long> {

    Optional<GatewayRoute> findByGatewayName(String gatewayName);

    List<GatewayRoute> findByActiveTrueOrderByPriorityAsc();
}
