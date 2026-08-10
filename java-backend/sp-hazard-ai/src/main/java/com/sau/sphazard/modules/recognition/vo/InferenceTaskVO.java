package com.sau.sphazard.modules.recognition.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class InferenceTaskVO {

    private Long id;

    private String taskNo;

    private String bizId;

    private Long mediaId;

    private String mediaNo;

    private Long sourceId;

    private Long siteId;

    private String requestSource;

    private Long modelVersionId;

    private String fileUrl;

    private String status;

    private String statusText;

    private Integer progress;

    private String promptText;

    private LocalDateTime requestedAt;

    private LocalDateTime finishedAt;

    private List<InferenceResultVO> results;
}
