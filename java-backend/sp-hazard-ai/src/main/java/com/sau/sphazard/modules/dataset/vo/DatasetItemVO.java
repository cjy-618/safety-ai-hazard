package com.sau.sphazard.modules.dataset.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DatasetItemVO {

    private Long id;
    private Long mediaId;
    private String mediaNo;
    private String fileName;
    private String fileUrl;
    private String itemStatus;
    private LocalDateTime createdAt;
}
