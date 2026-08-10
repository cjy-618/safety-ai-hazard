package com.sau.sphazard.modules.platform.entity;

import com.sau.sphazard.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
public class Site extends BaseEntity {

    private Long orgUnitId;
    private String siteCode;
    private String siteName;
    private String siteType;
    private String address;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String status;
    private String remark;
    private String createdBy;
    private String updatedBy;
}
