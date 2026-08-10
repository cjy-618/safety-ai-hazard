package com.sau.sphazard.modules.dataset.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DatasetVersionStatusDTO {

    @NotBlank(message = "版本状态不能为空")
    private String status;
}
