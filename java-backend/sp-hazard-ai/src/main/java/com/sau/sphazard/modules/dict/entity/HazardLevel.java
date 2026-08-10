package com.sau.sphazard.modules.dict.entity;

import com.sau.sphazard.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class HazardLevel extends BaseEntity {

    private String levelCode;
    private String levelName;
    private Integer riskScoreMin;
    private Integer riskScoreMax;
    private String colorCode;
    private Integer sortNo;
    private String status;
    private String remark;
}
