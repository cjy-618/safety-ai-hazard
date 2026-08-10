package com.sau.sphazard.modules.dataset.entity;

import com.sau.sphazard.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class Dataset extends BaseEntity {

    private String datasetCode;
    private String datasetName;
    private String datasetType;
    private Long orgUnitId;
    private String sceneScope;
    private String status;
    private String description;
    private String createdBy;
    private String updatedBy;
}
