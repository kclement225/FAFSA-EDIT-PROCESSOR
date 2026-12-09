package com.example.fafsa.edits.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Optional API-key protection, from fafsa.security.*. Off by default. When enabled the key must be
 * supplied (normally through the FAFSA_API_KEY environment variable), otherwise startup fails.
 */
@ConfigurationProperties(prefix = "fafsa.security")
public record SecurityProperties(Boolean enabled, String apiKey) {

    public SecurityProperties {
        enabled = enabled != null && enabled;
        if (enabled && (apiKey == null || apiKey.isBlank())) {
            throw new IllegalArgumentException(
                    "fafsa.security.enabled=true requires an API key. Set the FAFSA_API_KEY environment variable.");
        }
    }

    @Override
    public String toString() {
        return "SecurityProperties[enabled=" + enabled + ", apiKey=" + (apiKey == null ? "<unset>" : "<redacted>") + "]";
    }
}
