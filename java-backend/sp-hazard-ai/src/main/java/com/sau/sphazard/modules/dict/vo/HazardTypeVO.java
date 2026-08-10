package com.sau.sphazard.modules.dict.vo;

import lombok.Data;

@Data
public class HazardTypeVO {

    private Long id;
    private String typeCode;
    private String typeName;
    private String typeCategory;
    private Long defaultLevelId;
    private String defaultLevelName;
    private String description;
    private String status;
}
