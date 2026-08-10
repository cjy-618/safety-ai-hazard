package com.sau.sphazard.modules.platform.vo;

import lombok.Data;

@Data
public class PermissionVO {

    private Long id;
    private String permName;
    private String permCode;
    private String permType;
    private String method;
    private String path;
}
