package com.sau.sphazard.modules.platform.mapper;

import com.sau.sphazard.modules.platform.entity.SysUser;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface AuthMapper {

    SysUser selectUserByUsername(@Param("username") String username);

    SysUser selectUserById(@Param("id") Long id);

    List<String> selectRoleCodesByUserId(@Param("userId") Long userId);

    List<String> selectPermissionCodesByUserId(@Param("userId") Long userId);
}
