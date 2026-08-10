package com.sau.sphazard.modules.recognition.vo;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class InferenceResultVO {

    private Long id;

    private Integer resultNo;

    private Long hazardTypeId;

    private String hazardTypeName;

    private Long hazardLevelId;

    private String hazardLevelName;

    private BigDecimal score;

    private BigDecimal confidence;

    private String bboxJson;

    private String advice;

    private String rawResultJson;
}
