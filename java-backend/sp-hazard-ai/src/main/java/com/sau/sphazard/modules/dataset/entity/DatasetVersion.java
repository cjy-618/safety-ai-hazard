package com.sau.sphazard.modules.dataset.entity;

import com.sau.sphazard.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class DatasetVersion extends BaseEntity {

    private Long datasetId;
    private String versionCode;
    private String versionName;
    private Integer sampleCount;
    private Integer trainCount;
    private Integer valCount;
    private Integer testCount;
    private String buildStrategy;
    private Integer frozenFlag;
    private String description;
    private String createdBy;
}
