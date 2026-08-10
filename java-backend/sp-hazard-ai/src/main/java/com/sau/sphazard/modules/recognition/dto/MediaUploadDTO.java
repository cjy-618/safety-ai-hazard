package com.sau.sphazard.modules.recognition.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

@Data
public class MediaUploadDTO {

    @NotNull(message = "上传文件不能为空")
    private MultipartFile file;

    @Positive(message = "采集批次 ID 必须大于0")
    private Long batchId;

    @Positive(message = "数据来源 ID 必须大于0")
    private Long sourceId;

    @Positive(message = "组织 ID 必须大于0")
    private Long orgUnitId;

    @Positive(message = "场所 ID 必须大于0")
    private Long siteId;

    @Size(max = 128, message = "设备编号长度不能超过128")
    private String deviceCode;
}
