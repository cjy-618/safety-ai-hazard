package com.sau.sphazard.modules.recognition.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MediaUploadVO {

    private Long id;
    private String mediaNo;
    private Long sourceId;
    private Long siteId;
    private String deviceCode;
    private String fileName;
    private String fileUrl;
    private String thumbUrl;
    private String fileType;
    private String fileSuffix;
    private Long fileSize;
    private Integer width;
    private Integer height;
    private String qualityStatus;
    private String cleanStatus;
    private LocalDateTime createdAt;
}
