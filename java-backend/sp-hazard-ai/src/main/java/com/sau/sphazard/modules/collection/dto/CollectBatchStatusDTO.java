package com.sau.sphazard.modules.collection.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CollectBatchStatusDTO {

    @NotBlank(message = "状态不能为空")
    private String status;
}
