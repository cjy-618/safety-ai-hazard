package com.sau.sphazard.modules.collection.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CollectBatchVO {

    private Long id;
    private String batchNo;
    private String batchName;
    private Long sourceId;
    private String sourceName;
    private Long siteId;
    private String siteName;
    private String collector;
    private String status;
    private Integer totalCount;
    private Integer validCount;
    private LocalDateTime createdAt;
}
