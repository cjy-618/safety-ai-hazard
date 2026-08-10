package com.sau.sphazard.common.security;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    private String secret = "safety-ai-work-jwt-secret-for-dev-change-me";
    private long accessTokenTtlSeconds = 1800;
    private long refreshTokenTtlSeconds = 604800;
}
