package com.sau.sphazard.modules.recognition.entity;

import com.sau.sphazard.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
public class RawMedia extends BaseEntity {

    private String mediaNo;
    private Long batchId;
    private Long sourceId;
    private Long orgUnitId;
    private Long siteId;
    private String fileName;
    private String fileUrl;
    private String thumbUrl;
    private String fileType;
    private String fileSuffix;
    private Long fileSize;
    private String fileHash;
    private Integer width;
    private Integer height;
    private LocalDateTime shootTime;
    private LocalDateTime collectTime;
    private String collectLocation;
    private String deviceCode;
    private String qualityStatus;
    private String cleanStatus;
    private Integer sensitiveFlag;
    private String metaJson;
    private String remark;
}
