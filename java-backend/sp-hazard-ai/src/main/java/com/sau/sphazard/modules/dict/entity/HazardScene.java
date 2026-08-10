package com.sau.sphazard.modules.dict.entity;

import com.sau.sphazard.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class HazardScene extends BaseEntity {

    private String sceneCode;
    private String sceneName;
    private String sceneCategory;
    private String description;
    private Integer sortNo;
    private String status;
}
