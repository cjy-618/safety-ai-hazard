package com.sau.sphazard.modules.platform.controller;

import com.sau.sphazard.common.api.ApiResult;
import com.sau.sphazard.common.api.PageVO;
import com.sau.sphazard.common.exception.BusinessException;
import com.sau.sphazard.modules.platform.dto.RoleCreateDTO;
import com.sau.sphazard.modules.platform.dto.RolePermissionUpdateDTO;
import com.sau.sphazard.modules.platform.dto.UserCreateDTO;
import com.sau.sphazard.modules.platform.dto.UserPasswordResetDTO;
import com.sau.sphazard.modules.platform.dto.UserRoleUpdateDTO;
import com.sau.sphazard.modules.platform.dto.UserStatusDTO;
import com.sau.sphazard.modules.platform.mapper.UserAdminMapper;
import com.sau.sphazard.modules.platform.vo.PermissionVO;
import com.sau.sphazard.modules.platform.vo.RoleVO;
import com.sau.sphazard.modules.platform.vo.UserVO;
import jakarta.validation.Valid;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class UserAdminController {

    private final UserAdminMapper userAdminMapper;
    private final PasswordEncoder passwordEncoder;

    public UserAdminController(UserAdminMapper userAdminMapper, PasswordEncoder passwordEncoder) {
        this.userAdminMapper = userAdminMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/users")
    public ApiResult<PageVO<UserVO>> users(@RequestParam(required = false) String keyword,
                                           @RequestParam(defaultValue = "1") Integer pageNum,
                                           @RequestParam(defaultValue = "10") Integer pageSize) {
        int safePageNum = safePageNum(pageNum);
        int safePageSize = safePageSize(pageSize);
        long total = userAdminMapper.countUsers(keyword);
        List<UserVO> rows = userAdminMapper.selectUserPage(keyword, offset(safePageNum, safePageSize), safePageSize);
        return ApiResult.success(PageVO.of(total, rows));
    }

    @PostMapping("/users")
    public ApiResult<UserVO> createUser(@Valid @RequestBody UserCreateDTO dto) {
        if (userAdminMapper.selectUserByUsername(dto.getUsername()) != null) {
            throw new BusinessException("用户名已存在");
        }
        userAdminMapper.insertUser(dto, passwordEncoder.encode(dto.getPassword()));
        updateUserRoles(dto.getId(), dto.getRoleIds());
        return ApiResult.success(userAdminMapper.selectUserById(dto.getId()));
    }

    @PatchMapping("/users/{id}/status")
    public ApiResult<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody UserStatusDTO dto) {
        ensureUserExists(id);
        userAdminMapper.updateUserStatus(id, dto.getStatus() == 1 ? 1 : 0);
        return ApiResult.success();
    }

    @PatchMapping("/users/{id}/password")
    public ApiResult<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody UserPasswordResetDTO dto) {
        ensureUserExists(id);
        if (dto.getPassword().length() < 6) {
            throw new BusinessException("新密码长度不能少于 6 位");
        }
        userAdminMapper.updateUserPassword(id, passwordEncoder.encode(dto.getPassword()));
        return ApiResult.success();
    }

    @PutMapping("/users/{id}/roles")
    public ApiResult<Void> updateRoles(@PathVariable Long id, @RequestBody UserRoleUpdateDTO dto) {
        ensureUserExists(id);
        updateUserRoles(id, dto.getRoleIds());
        return ApiResult.success();
    }

    @GetMapping("/roles")
    public ApiResult<List<RoleVO>> roles() {
        return ApiResult.success(userAdminMapper.selectRoles());
    }

    @PostMapping("/roles")
    public ApiResult<RoleVO> createRole(@Valid @RequestBody RoleCreateDTO dto) {
        if (userAdminMapper.selectRoleByCode(dto.getRoleCode()) != null) {
            throw new BusinessException("角色编码已存在");
        }
        userAdminMapper.insertRole(dto);
        return ApiResult.success(userAdminMapper.selectRoleById(dto.getId()));
    }

    @GetMapping("/roles/{id}/permissions")
    public ApiResult<List<PermissionVO>> rolePermissions(@PathVariable Long id) {
        ensureRoleExists(id);
        return ApiResult.success(userAdminMapper.selectRolePermissions(id));
    }

    @PutMapping("/roles/{id}/permissions")
    public ApiResult<Void> updateRolePermissions(@PathVariable Long id, @RequestBody RolePermissionUpdateDTO dto) {
        ensureRoleExists(id);
        userAdminMapper.deleteRolePermissions(id);
        if (!CollectionUtils.isEmpty(dto.getPermissionIds())) {
            userAdminMapper.insertRolePermissions(id, dto.getPermissionIds());
        }
        return ApiResult.success();
    }

    @GetMapping("/permissions")
    public ApiResult<List<PermissionVO>> permissions() {
        return ApiResult.success(userAdminMapper.selectPermissions());
    }

    private void ensureUserExists(Long id) {
        if (userAdminMapper.selectUserById(id) == null) {
            throw new BusinessException("用户不存在");
        }
    }

    private void ensureRoleExists(Long id) {
        if (userAdminMapper.selectRoleById(id) == null) {
            throw new BusinessException("角色不存在");
        }
    }

    private void updateUserRoles(Long userId, List<Long> roleIds) {
        userAdminMapper.deleteUserRoles(userId);
        if (!CollectionUtils.isEmpty(roleIds)) {
            userAdminMapper.insertUserRoles(userId, roleIds);
        }
    }

    private int safePageNum(Integer pageNum) {
        return Math.max(1, pageNum == null ? 1 : pageNum);
    }

    private int safePageSize(Integer pageSize) {
        return Math.max(1, Math.min(pageSize == null ? 10 : pageSize, 100));
    }

    private int offset(int pageNum, int pageSize) {
        return (pageNum - 1) * pageSize;
    }
}
