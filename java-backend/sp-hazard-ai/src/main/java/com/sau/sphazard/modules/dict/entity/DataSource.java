package com.sau.sphazard.modules.dict.entity;

import com.sau.sphazard.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class DataSource extends BaseEntity {

    private String sourceCode;
    private String sourceName;
    private String sourceType;
    private Long siteId;
    private String deviceCode;
    private Long ownerOrgId;
    private String status;
    private String remark;
}
