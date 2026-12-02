package com.cqgc.samp.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 业务配置项。
 */
@Data
@Component
@ConfigurationProperties(prefix = "samp")
public class SampProperties {

    private Jwt jwt = new Jwt();
    private Openapi openapi = new Openapi();

    @Data
    public static class Jwt {
        private String secret;
        private long expireSeconds = 7200;
    }

    @Data
    public static class Openapi {
        private int signWindowSeconds = 300;
    }
}
