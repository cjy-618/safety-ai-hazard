package com.sau.sphazard.modules.review.entity;

import com.sau.sphazard.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
public class ReviewRecord extends BaseEntity {

    private Long taskId;
    private Long inferenceResultId;
    private String reviewStatus;
    private String reviewStatusText;
    private Long finalHazardTypeId;
    private Long finalLevelId;
    private String reviewComment;
    private String reviewer;
    private LocalDateTime reviewTime;
}
