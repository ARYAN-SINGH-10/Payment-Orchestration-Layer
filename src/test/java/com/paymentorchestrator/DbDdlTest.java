package com.paymentorchestrator;

import org.junit.jupiter.api.Test;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.sql.SQLException;

public class DbDdlTest {
    @Test
    public void testDdl() throws Exception {
        try (Connection conn = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/payment_orchestrator_db?user=root&password=aryan&allowPublicKeyRetrieval=true&useSSL=false&serverTimezone=UTC")) {
            try (Statement stmt = conn.createStatement()) {
                String ddl = "create table `gateway_health_metrics` (\n" +
                        "        `failure_count` integer not null,\n" +
                        "        `success_count` integer not null,\n" +
                        "        `success_rate` decimal(5,2) not null,\n" +
                        "        `gateway_route_id` bigint not null,\n" +
                        "        `id` bigint not null auto_increment,\n" +
                        "        `latency_ms` bigint not null,\n" +
                        "        `recorded_at` datetime(6) not null,\n" +
                        "        `circuit_breaker_state` enum ('CLOSED','HALF_OPEN','OPEN') not null,\n" +
                        "        `payment_method` varchar(255) not null,\n" +
                        "        `status` enum ('DEGRADED','DOWN','HEALTHY') not null,\n" +
                        "        `notes` TEXT,\n" +
                        "        primary key (`id`)\n" +
                        "    ) engine=InnoDB";
                stmt.execute(ddl);
                System.out.println("DDL SUCCESSFUL");
            } catch (SQLException e) {
                System.err.println("DDL FAILED: " + e.getMessage());
                e.printStackTrace();
            }
            try (Statement stmt = conn.createStatement()) {
                String ddl2 = "create table `webhook_queue` (\n" +
                        "        `retry_count` integer not null,\n" +
                        "        `created_at` datetime(6) not null,\n" +
                        "        `id` bigint not null auto_increment,\n" +
                        "        `last_error` varchar(255),\n" +
                        "        `next_attempt_at` datetime(6) not null,\n" +
                        "        `updated_at` datetime(6) not null,\n" +
                        "        `event_id` varchar(255) not null,\n" +
                        "        `provider` varchar(255) not null,\n" +
                        "        `signature_header` varchar(255),\n" +
                        "        `status` enum ('COMPLETED','FAILED_DLQ','PENDING','RETRYING') not null,\n" +
                        "        `payload` TEXT not null,\n" +
                        "        primary key (`id`)\n" +
                        "    ) engine=InnoDB";
                stmt.execute(ddl2);
                System.out.println("DDL2 SUCCESSFUL");
            } catch (SQLException e) {
                System.err.println("DDL2 FAILED: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }
}
