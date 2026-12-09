package com.example.fafsa.edits.engine;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Limits for the batch endpoint, from fafsa.batch.*. */
@ConfigurationProperties(prefix = "fafsa.batch")
public record BatchProperties(Integer maxSize) {

    static final int DEFAULT_MAX_SIZE = 1000;

    public BatchProperties {
        if (maxSize == null) {
            maxSize = DEFAULT_MAX_SIZE;
        } else if (maxSize < 1) {
            throw new IllegalArgumentException("fafsa.batch.max-size must be at least 1");
        }
    }
}
