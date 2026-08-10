package com.sau.sphazard.modules.platform.mapper;

import com.sau.sphazard.modules.platform.dto.RoleCreateDTO;
import com.sau.sphazard.modules.platform.dto.UserCreateDTO;
import com.sau.sphazard.modules.platform.vo.PermissionVO;
import com.sau.sphazard.modules.platform.vo.RoleVO;
import com.sau.sphazard.modules.platform.vo.UserVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface UserAdminMapper {

    long countUsers(@Param("keyword") String keyword);

    List<UserVO> selectUserPage(@Param("keyword") String keyword,
                                @Param("offset") int offset,
                                @Param("limit") int limit);

    UserVO selectUserById(@Param("id") Long id);

    UserVO selectUserByUsername(@Param("username") String username);

    int insertUser(@Param("dto") UserCreateDTO dto,
                   @Param("password") String password);

    int updateUserStatus(@Param("id") Long id,
                         @Param("status") Integer status);

    int updateUserPassword(@Param("id") Long id,
                           @Param("password") String password);

    void deleteUserRoles(@Param("userId") Long userId);

    void insertUserRoles(@Param("userId") Long userId,
                         @Param("roleIds") List<Long> roleIds);

    List<RoleVO> selectRoles();

    RoleVO selectRoleById(@Param("id") Long id);

    RoleVO selectRoleByCode(@Param("roleCode") String roleCode);

    int insertRole(@Param("dto") RoleCreateDTO dto);

    List<PermissionVO> selectRolePermissions(@Param("roleId") Long roleId);

    List<PermissionVO> selectPermissions();

    void deleteRolePermissions(@Param("roleId") Long roleId);

    void insertRolePermissions(@Param("roleId") Long roleId,
                               @Param("permissionIds") List<Long> permissionIds);
}
