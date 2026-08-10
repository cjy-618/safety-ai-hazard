package com.sau.sphazard.modules.dataset.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DatasetVersionVO {

    private Long id;
    private String versionCode;
    private String versionName;
    private Integer sampleCount;
    private Integer trainCount;
    private Integer valCount;
    private Integer testCount;
    private Integer frozenFlag;
    private String description;
    private String statusText;
    private Boolean currentVersion;
    private LocalDateTime createdAt;
}
