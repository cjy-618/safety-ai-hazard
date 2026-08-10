package com.sau.sphazard.common.security;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class AuthUser {

    private Long userId;
    private String username;
    private String displayName;
    private List<String> roleCodes = new ArrayList<>();
    private List<String> permissionCodes = new ArrayList<>();
}
