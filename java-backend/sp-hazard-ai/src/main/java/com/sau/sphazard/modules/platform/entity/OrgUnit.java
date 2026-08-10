package com.sau.sphazard.modules.platform.entity;

import com.sau.sphazard.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class OrgUnit extends BaseEntity {

    private Long parentId;
    private String orgCode;
    private String orgName;
    private String orgType;
    private Integer sortNo;
    private String status;
    private String remark;
    private String createdBy;
    private String updatedBy;
}
