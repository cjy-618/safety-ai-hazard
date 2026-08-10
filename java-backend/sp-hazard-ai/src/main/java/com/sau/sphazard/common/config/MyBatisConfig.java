package com.sau.sphazard.common.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "app.mybatis.mapper-scan-enabled", havingValue = "true")
@MapperScan({
        "com.sau.sphazard.modules.dict.mapper",
        "com.sau.sphazard.modules.platform.mapper",
        "com.sau.sphazard.modules.recognition.mapper",
        "com.sau.sphazard.modules.review.mapper",
        "com.sau.sphazard.modules.collection.mapper",
        "com.sau.sphazard.modules.dataset.mapper"
})
public class MyBatisConfig {
}
