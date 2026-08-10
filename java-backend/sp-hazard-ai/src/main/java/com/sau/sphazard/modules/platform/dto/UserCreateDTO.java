package com.sau.sphazard.modules.platform.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

@Data
public class UserCreateDTO {

    private Long id;

    @NotBlank(message = "用户名不能为空")
    private String username;

    private String phone;

    @NotBlank(message = "密码不能为空")
    private String password;

    private List<Long> roleIds;
}
