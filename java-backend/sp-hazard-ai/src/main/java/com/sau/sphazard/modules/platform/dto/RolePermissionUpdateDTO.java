package com.sau.sphazard.modules.platform.dto;

import lombok.Data;

import java.util.List;

@Data
public class RolePermissionUpdateDTO {

    private List<Long> permissionIds;
}
