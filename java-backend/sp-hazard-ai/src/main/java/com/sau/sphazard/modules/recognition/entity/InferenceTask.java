package com.sau.sphazard.modules.recognition.entity;

import com.sau.sphazard.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
public class InferenceTask extends BaseEntity {

    private String taskNo;
    private String bizId;
    private Long mediaId;
    private Long orgUnitId;
    private Long siteId;
    private String requestSource;
    private String promptText;
    private Long modelVersionId;
    private String status;
    private Integer retryCount;
    private String requestedBy;
    private LocalDateTime requestedAt;
    private LocalDateTime finishedAt;
    private String errorCode;
    private String errorMessage;
}
