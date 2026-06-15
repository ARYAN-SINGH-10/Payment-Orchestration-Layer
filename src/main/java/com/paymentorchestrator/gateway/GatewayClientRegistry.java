package com.paymentorchestrator.gateway;

import com.paymentorchestrator.exception.GatewayNotFoundException;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class GatewayClientRegistry {

    private final Map<String, GatewayClient> clientsByName = new HashMap<>();

    public GatewayClientRegistry(List<GatewayClient> gatewayClients) {
        for (GatewayClient client : gatewayClients) {
            clientsByName.put(normalize(client.getGatewayName()), client);
        }
    }

    public GatewayClient getClient(String gatewayName) {
        GatewayClient client = clientsByName.get(normalize(gatewayName));
        if (client == null) {
            throw new GatewayNotFoundException("No gateway client registered for: " + gatewayName);
        }
        return client;
    }

    public boolean isSupported(String gatewayName) {
        return clientsByName.containsKey(normalize(gatewayName));
    }

    private String normalize(String gatewayName) {
        return gatewayName == null ? "" : gatewayName.trim().toUpperCase(Locale.ROOT);
    }
}
