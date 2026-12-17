package org.strawberries.gatewayservice.config;

import java.util.List;
import java.util.UUID;

public final class RequestIds {

    public static final String HEADER = "X-Request-Id";

    private RequestIds() {
    }

    public static String normalize(List<String> values) {
        if (values != null) {
            for (String value : values) {
                if (value != null && !value.isBlank()) {
                    String trimmed = value.trim();
                    if (trimmed.length() <= 128) {
                        return trimmed;
                    }
                }
            }
        }
        return UUID.randomUUID().toString();
    }
}
