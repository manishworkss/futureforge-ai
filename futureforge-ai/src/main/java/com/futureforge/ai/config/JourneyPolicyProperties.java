package com.futureforge.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "app.journey")
public class JourneyPolicyProperties {
    private int initialBeginnerMax = 10;
    private int initialIntermediateMax = 20;
    private int stepPassThreshold = 95;
    private int finalPassThreshold = 85;
    private int finalBeginnerMaxAttempts = 3;
    private int finalIntermediateMaxAttempts = 3;
    private int finalAdvancedMaxAttempts = 2;
    private String publicVerifyBaseUrl = "http://localhost:3000";
}
