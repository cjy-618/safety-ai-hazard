package com.sau.sphazard.modules.review.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ReviewCreateDTO {

    @NotNull(message = "识别任务 ID 不能为空")
    private Long taskId;

    private Long inferenceResultId;
}
