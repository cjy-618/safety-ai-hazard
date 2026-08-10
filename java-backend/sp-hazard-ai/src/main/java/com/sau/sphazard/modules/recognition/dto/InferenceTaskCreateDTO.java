package com.sau.sphazard.modules.recognition.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class InferenceTaskCreateDTO {

    @Positive(message = "素材 ID 必须大于 0")
    private Long mediaId;

    private List<Long> mediaIds;

    private String bizId;

    private String requestSource;

    private String promptText;

    private Long modelVersionId;

    private String detectMode;

    @DecimalMin(value = "0.1", message = "置信度阈值不能小于 0.1")
    @DecimalMax(value = "0.99", message = "置信度阈值不能大于 0.99")
    private BigDecimal confidenceThreshold;

    private String reviewPolicy;
}
