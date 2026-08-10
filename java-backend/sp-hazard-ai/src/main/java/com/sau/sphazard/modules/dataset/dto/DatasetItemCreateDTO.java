package com.sau.sphazard.modules.dataset.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DatasetItemCreateDTO {

    @NotNull(message = "素材 ID 不能为空")
    private Long mediaId;
}
