package com.sau.sphazard.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sau.sphazard.common.api.ApiResult;
import com.sau.sphazard.common.exception.BusinessException;
import com.sau.sphazard.common.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        try {
            AuthUser user = jwtTokenProvider.parseAccessToken(resolveToken(request));
            AuthContext.set(user);
            String permission = resolveRequiredPermission(request);
            if (StringUtils.hasText(permission) && !hasPermission(user, permission)) {
                AuthContext.clear();
                writeError(response, ErrorCode.FORBIDDEN.getCode(), ErrorCode.FORBIDDEN.getMsg());
                return false;
            }
            return true;
        } catch (BusinessException ex) {
            AuthContext.clear();
            writeError(response, ex.getCode(), ex.getMessage());
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        AuthContext.clear();
    }

    private String resolveToken(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (StringUtils.hasText(authorization) && authorization.startsWith(BEARER_PREFIX)) {
            return authorization.substring(BEARER_PREFIX.length());
        }
        return request.getHeader("X-Access-Token");
    }

    private boolean hasPermission(AuthUser user, String permission) {
        List<String> roles = user.getRoleCodes();
        List<String> permissions = user.getPermissionCodes();
        return roles.contains("ROLE_SUPER_ADMIN") || permissions.contains(permission);
    }

    private String resolveRequiredPermission(HttpServletRequest request) {
        String path = request.getRequestURI();
        String method = request.getMethod();
        String contextPath = request.getContextPath();
        if (StringUtils.hasText(contextPath) && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }

        if (path.startsWith("/api/auth") || path.startsWith("/api/platform/options")
                || ("GET".equals(method) && path.startsWith("/api/dict/hazard-types"))) {
            return null;
        }
        String apiPermission = resolveApiPermission(method, path);
        if (StringUtils.hasText(apiPermission)) {
            return apiPermission;
        }

        if (path.startsWith("/api/admin")) {
            return "menu:rbac";
        }

        if (path.startsWith("/api/dashboard")) {
            return "menu:dashboard";
        }
        if (path.startsWith("/api/v1/inference") || path.startsWith("/api/inference") || path.startsWith("/api/media")) {
            return "menu:recognition";
        }
        if (path.startsWith("/api/review")) {
            return "menu:review";
        }
        if (path.startsWith("/api/collection")) {
            return "menu:collection";
        }
        if (path.startsWith("/api/datasets")) {
            return "menu:dataset";
        }
        if (path.startsWith("/api/dict")) {
            return "menu:dictionary";
        }
        if (path.startsWith("/api/stats")) {
            return "menu:stats";
        }
        return null;
    }

    private String resolveApiPermission(String method, String path) {
        if ("GET".equals(method) && path.equals("/api/dashboard/summary")) {
            return "api:dashboard:overview";
        }
        if ("GET".equals(method) && path.equals("/api/stats/summary")) {
            return "api:stats:overview";
        }
        if ("POST".equals(method) && path.equals("/api/media/upload")) {
            return "api:media:upload";
        }
        if ("POST".equals(method) && (path.equals("/api/inference/tasks") || path.equals("/api/v1/inference/tasks"))) {
            return "api:inference:task:create";
        }
        if ("GET".equals(method) && (matches(path, "/api/inference/tasks/*/results") || matches(path, "/api/v1/inference/tasks/*/results"))) {
            return "api:inference:result:list";
        }
        if ("GET".equals(method) && (matches(path, "/api/inference/tasks/*") || matches(path, "/api/v1/inference/tasks/*"))) {
            return "api:inference:task:detail";
        }
        if ("GET".equals(method) && path.equals("/api/inference/tasks")) {
            return "api:inference:task:detail";
        }
        if ("GET".equals(method) && matches(path, "/api/inference/media/*/latest-task")) {
            return "api:inference:task:detail";
        }
        if ("GET".equals(method) && path.startsWith("/api/media")) {
            return "api:recognition:options";
        }
        if ("POST".equals(method) && path.equals("/api/review/records")) {
            return "api:inference:review-request";
        }
        if ("GET".equals(method) && path.startsWith("/api/review/records")) {
            return "api:review:list";
        }
        if ("PATCH".equals(method) && matches(path, "/api/review/records/*/claim")) {
            return "api:review:claim";
        }
        if ("PUT".equals(method) && matches(path, "/api/review/records/*/decision")) {
            return "api:review:decision";
        }
        if ("GET".equals(method) && path.startsWith("/api/collection/batches")) {
            return "api:collection:batch:list";
        }
        if ("POST".equals(method) && path.equals("/api/collection/batches")) {
            return "api:collection:batch:create";
        }
        if ("PATCH".equals(method) && matches(path, "/api/collection/batches/*/status")) {
            return "api:collection:batch:create";
        }
        if ("GET".equals(method) && path.startsWith("/api/datasets/versions")) {
            return "api:dataset:version:list";
        }
        if ("POST".equals(method) && path.equals("/api/datasets/versions")) {
            return "api:dataset:version:create";
        }
        if ("PATCH".equals(method) && matches(path, "/api/datasets/versions/*/status")) {
            return "api:dataset:version:create";
        }
        if ("GET".equals(method) && path.startsWith("/api/datasets/items")) {
            return "api:dataset:version:item:list";
        }
        if ("POST".equals(method) && path.equals("/api/datasets/items")) {
            return "api:dataset-item:import-from-task";
        }
        if ("DELETE".equals(method) && matches(path, "/api/datasets/items/*")) {
            return "api:dataset:item:delete";
        }
        if ("POST".equals(method) && path.equals("/api/dict/hazard-types")) {
            return "api:dict:hazard-type:create";
        }
        if ("PUT".equals(method) && matches(path, "/api/dict/hazard-types/*")) {
            return "api:dict:hazard-type:update";
        }
        if ("GET".equals(method) && path.equals("/api/admin/users")) {
            return "api:admin:user:list";
        }
        if ("POST".equals(method) && path.equals("/api/admin/users")) {
            return "api:admin:user:create";
        }
        if ("PATCH".equals(method) && matches(path, "/api/admin/users/*/status")) {
            return "api:admin:user:status";
        }
        if ("PATCH".equals(method) && matches(path, "/api/admin/users/*/password")) {
            return "api:admin:user:password";
        }
        if ("PUT".equals(method) && matches(path, "/api/admin/users/*/roles")) {
            return "api:admin:user:roles";
        }
        if ("GET".equals(method) && path.equals("/api/admin/roles")) {
            return "api:admin:role:list";
        }
        if ("POST".equals(method) && path.equals("/api/admin/roles")) {
            return "api:admin:role:create";
        }
        if ("GET".equals(method) && matches(path, "/api/admin/roles/*/permissions")) {
            return "api:admin:role:permissions";
        }
        if ("PUT".equals(method) && matches(path, "/api/admin/roles/*/permissions")) {
            return "api:admin:role:permissions:update";
        }
        if ("GET".equals(method) && path.equals("/api/admin/permissions")) {
            return "api:admin:permission:list";
        }
        return null;
    }

    private boolean matches(String path, String pattern) {
        String[] pathParts = path.split("/");
        String[] patternParts = pattern.split("/");
        if (pathParts.length != patternParts.length) {
            return false;
        }
        for (int index = 0; index < patternParts.length; index += 1) {
            if (!"*".equals(patternParts[index]) && !patternParts[index].equals(pathParts[index])) {
                return false;
            }
        }
        return true;
    }

    private void writeError(HttpServletResponse response, int code, String msg) throws Exception {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), ApiResult.fail(code, msg));
    }
}
