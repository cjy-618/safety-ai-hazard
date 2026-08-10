package com.sau.sphazard.modules.dict.entity;

import com.sau.sphazard.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class HazardType extends BaseEntity {

    private String typeCode;
    private String typeName;
    private String typeCategory;
    private Long hazardSceneId;
    private Long defaultLevelId;
    private String objectType;
    private Integer behaviorFlag;
    private String description;
    private String status;
}
