package com.sau.sphazard.modules.review.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReviewDecisionDTO {

    @NotBlank(message = "复核状态不能为空")
    private String reviewStatus;

    @NotNull(message = "最终隐患等级不能为空")
    private Long finalLevelId;

    private Long finalHazardTypeId;

    @Size(max = 500, message = "复核意见长度不能超过500")
    private String reviewComment;

    private String reviewer;
}
