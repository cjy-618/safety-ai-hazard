package com.sau.sphazard.modules.recognition.entity;

import com.sau.sphazard.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
public class InferenceResult extends BaseEntity {

    private Long taskId;
    private Integer resultNo;
    private Long hazardTypeId;
    private Long hazardLevelId;
    private BigDecimal score;
    private BigDecimal confidence;
    private String bboxJson;
    private String segmentJson;
    private String reasonText;
    private String ruleMatchJson;
    private String rawResultJson;
}
