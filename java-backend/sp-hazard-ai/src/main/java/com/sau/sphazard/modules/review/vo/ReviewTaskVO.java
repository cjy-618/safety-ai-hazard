package com.sau.sphazard.modules.review.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ReviewTaskVO {

    private Long id;
    private Long taskId;
    private String taskNo;
    private Long inferenceResultId;
    private String hazardTypeName;
    private String hazardLevelName;
    private Long finalHazardTypeId;
    private Long finalLevelId;
    private String reviewStatus;
    private String reviewStatusText;
    private String reviewComment;
    private String mediaNo;
    private String fileUrl;
    private BigDecimal confidence;
    private String bboxJson;
    private LocalDateTime createdAt;
}
