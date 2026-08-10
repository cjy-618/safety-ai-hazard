package com.sau.sphazard.modules.collection.entity;

import com.sau.sphazard.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
public class CollectBatch extends BaseEntity {

    private String batchNo;
    private String batchName;
    private Long sourceId;
    private Long orgUnitId;
    private Long siteId;
    private LocalDate collectDate;
    private String collector;
    private String status;
    private Integer totalCount;
    private Integer validCount;
    private Integer invalidCount;
    private Integer duplicateCount;
    private String remark;
}
