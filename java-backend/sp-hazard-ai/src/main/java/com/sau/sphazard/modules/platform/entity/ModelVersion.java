package com.sau.sphazard.modules.platform.entity;

import com.sau.sphazard.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ModelVersion extends BaseEntity {

    private String modelCode;
    private String modelName;
    private String modelType;
    private String framework;
    private String versionTag;
    private String deployEnv;
    private String serviceUrl;
    private String status;
    private String configJson;
}
