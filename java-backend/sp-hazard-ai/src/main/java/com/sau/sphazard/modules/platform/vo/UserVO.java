package com.sau.sphazard.modules.platform.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class UserVO {

    private Long id;
    private String username;
    private String phone;
    private Integer status;
    private String statusText;
    private List<Long> roleIds;
    private List<String> roleNames;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
