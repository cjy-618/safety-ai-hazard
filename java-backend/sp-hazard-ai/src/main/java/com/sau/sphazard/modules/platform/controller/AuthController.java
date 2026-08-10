package com.sau.sphazard.modules.platform.controller;

import com.sau.sphazard.common.api.ApiResult;
import com.sau.sphazard.common.security.AuthContext;
import com.sau.sphazard.common.security.AuthUser;
import com.sau.sphazard.modules.dict.mapper.HazardTypeMapper;
import com.sau.sphazard.modules.platform.dto.LoginDTO;
import com.sau.sphazard.modules.platform.dto.RefreshTokenDTO;
import com.sau.sphazard.modules.platform.service.AuthService;
import com.sau.sphazard.modules.platform.vo.LoginOverviewVO;
import com.sau.sphazard.modules.platform.vo.LoginVO;
import com.sau.sphazard.modules.recognition.mapper.InferenceTaskMapper;
import com.sau.sphazard.modules.recognition.mapper.RawMediaMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final RawMediaMapper rawMediaMapper;
    private final InferenceTaskMapper inferenceTaskMapper;
    private final HazardTypeMapper hazardTypeMapper;

    @PostMapping("/login")
    public ApiResult<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return ApiResult.success(authService.login(dto));
    }

    @PostMapping("/refresh")
    public ApiResult<LoginVO> refresh(@Valid @RequestBody RefreshTokenDTO dto) {
        return ApiResult.success(authService.refresh(dto.getRefreshToken()));
    }

    @GetMapping("/login-overview")
    public ApiResult<LoginOverviewVO> loginOverview() {
        LoginOverviewVO vo = new LoginOverviewVO();
        vo.setTotalSamples(rawMediaMapper.countAll());
        vo.setTodayTasks(inferenceTaskMapper.countToday());
        vo.setHazardTypes(hazardTypeMapper.countList(null));
        return ApiResult.success(vo);
    }

    @GetMapping({"/me", "/current-user"})
    public ApiResult<LoginVO> me() {
        AuthUser user = AuthContext.get();
        LoginVO vo = new LoginVO();
        vo.setUserId(user.getUserId());
        vo.setUsername(user.getUsername());
        vo.setDisplayName(user.getDisplayName());
        vo.setRoleCodes(user.getRoleCodes());
        vo.setPermissionCodes(user.getPermissionCodes());
        return ApiResult.success(vo);
    }

    @GetMapping("/menus")
    public ApiResult<List<String>> menus() {
        AuthUser user = AuthContext.get();
        return ApiResult.success(user.getPermissionCodes().stream()
                .filter(code -> code.startsWith("menu:"))
                .toList());
    }

    @PostMapping("/logout")
    public ApiResult<Void> logout() {
        return ApiResult.success();
    }
}
