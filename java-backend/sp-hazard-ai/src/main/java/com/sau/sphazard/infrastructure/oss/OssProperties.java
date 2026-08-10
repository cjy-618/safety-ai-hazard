package com.sau.sphazard.infrastructure.oss;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "aliyun.oss")
public class OssProperties {

    private String endpoint;
    private String bucketName;
    private String region;
    private String publicDomain;
    private String rootDir = "sp-hazard-ai";
    private String rawDir = "raw";
    private String defaultBatchNo = "BATCH-0";
}
