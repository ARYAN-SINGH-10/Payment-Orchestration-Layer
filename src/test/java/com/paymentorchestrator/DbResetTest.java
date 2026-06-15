package com.paymentorchestrator;

import org.junit.jupiter.api.Test;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

public class DbResetTest {
    @Test
    public void resetDb() throws Exception {
        try (Connection conn = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/?user=root&password=aryan&allowPublicKeyRetrieval=true&useSSL=false&serverTimezone=UTC")) {
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("DROP DATABASE IF EXISTS payment_orchestrator_db");
                stmt.execute("CREATE DATABASE payment_orchestrator_db");
                System.out.println("DATABASE RESET SUCCESSFUL");
            }
        }
    }
}
