package com.sau.sphazard.modules.platform.service;

import com.sau.sphazard.common.exception.BusinessException;
import com.sau.sphazard.common.exception.ErrorCode;
import com.sau.sphazard.common.security.AuthUser;
import com.sau.sphazard.common.security.JwtTokenPair;
import com.sau.sphazard.common.security.JwtTokenProvider;
import com.sau.sphazard.modules.platform.dto.LoginDTO;
import com.sau.sphazard.modules.platform.entity.SysUser;
import com.sau.sphazard.modules.platform.mapper.AuthMapper;
import com.sau.sphazard.modules.platform.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthMapper authMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public LoginVO login(LoginDTO dto) {
        SysUser user = authMapper.selectUserByUsername(dto.getUsername());
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        return createLoginVO(buildAuthUser(user));
    }

    public LoginVO refresh(String refreshToken) {
        Long userId = jwtTokenProvider.parseRefreshTokenUserId(refreshToken);
        SysUser user = authMapper.selectUserById(userId);
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "登录状态已失效，请重新登录");
        }
        return createLoginVO(buildAuthUser(user));
    }

    private AuthUser buildAuthUser(SysUser user) {
        AuthUser authUser = new AuthUser();
        authUser.setUserId(user.getId());
        authUser.setUsername(user.getUsername());
        authUser.setDisplayName(user.getUsername());

        List<String> roleCodes = authMapper.selectRoleCodesByUserId(user.getId());
        List<String> permissionCodes = authMapper.selectPermissionCodesByUserId(user.getId());
        authUser.setRoleCodes(CollectionUtils.isEmpty(roleCodes) ? List.of() : roleCodes);
        authUser.setPermissionCodes(CollectionUtils.isEmpty(permissionCodes) ? List.of() : permissionCodes);
        return authUser;
    }

    private LoginVO createLoginVO(AuthUser authUser) {
        JwtTokenPair tokenPair = jwtTokenProvider.createTokenPair(authUser);
        LoginVO vo = new LoginVO();
        vo.setUserId(authUser.getUserId());
        vo.setUsername(authUser.getUsername());
        vo.setDisplayName(authUser.getDisplayName());
        vo.setRoleCodes(authUser.getRoleCodes());
        vo.setPermissionCodes(authUser.getPermissionCodes());
        vo.setAccessToken(tokenPair.getAccessToken());
        vo.setRefreshToken(tokenPair.getRefreshToken());
        vo.setTokenType(tokenPair.getTokenType());
        vo.setExpiresIn(tokenPair.getExpiresIn());
        vo.setRefreshExpiresIn(tokenPair.getRefreshExpiresIn());
        return vo;
    }
}
