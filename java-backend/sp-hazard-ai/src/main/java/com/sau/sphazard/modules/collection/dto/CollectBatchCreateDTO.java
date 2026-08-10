package com.sau.sphazard.modules.collection.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CollectBatchCreateDTO {

    @Size(max = 64, message = "批次号长度不能超过64")
    private String batchNo;

    @Size(max = 128, message = "批次名称长度不能超过128")
    private String batchName;

    private Long sourceId;

    private Long siteId;

    @Size(max = 64, message = "采集负责人长度不能超过64")
    private String collector;

    @Size(max = 500, message = "备注长度不能超过500")
    private String remark;
}
