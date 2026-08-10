package com.sau.sphazard.modules.platform.vo;

import lombok.Data;

import java.util.List;

@Data
public class LoginVO {

    private Long userId;
    private String username;
    private String displayName;
    private String accessToken;
    private String refreshToken;
    private String tokenType;
    private Long expiresIn;
    private Long refreshExpiresIn;
    private List<String> roleCodes;
    private List<String> permissionCodes;
}
