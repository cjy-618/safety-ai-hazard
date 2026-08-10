package com.sau.sphazard.infrastructure.websocket;

import com.sau.sphazard.common.exception.BusinessException;
import com.sau.sphazard.common.security.AuthUser;
import com.sau.sphazard.common.security.JwtTokenProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.Map;

@Component
public class InferenceWebSocketAuthInterceptor implements HandshakeInterceptor {

    public static final String ATTR_AUTH_USER = "authUser";
    public static final String ATTR_TASK_NO = "taskNo";

    private final JwtTokenProvider jwtTokenProvider;

    public InferenceWebSocketAuthInterceptor(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        try {
            HttpServletRequest servletRequest = ((ServletServerHttpRequest) request).getServletRequest();
            String accessToken = servletRequest.getParameter("accessToken");
            AuthUser user = jwtTokenProvider.parseAccessToken(accessToken);
            if (!hasRecognitionPermission(user)) {
                response.setStatusCode(HttpStatus.FORBIDDEN);
                return false;
            }

            String taskNo = resolveTaskNo(request.getURI());
            if (!StringUtils.hasText(taskNo)) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }

            attributes.put(ATTR_AUTH_USER, user);
            attributes.put(ATTR_TASK_NO, taskNo);
            return true;
        } catch (BusinessException ex) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
    }

    private boolean hasRecognitionPermission(AuthUser user) {
        List<String> roleCodes = user.getRoleCodes();
        List<String> permissionCodes = user.getPermissionCodes();
        return roleCodes.contains("ROLE_SUPER_ADMIN")
                || permissionCodes.contains("menu:recognition")
                || permissionCodes.contains("api:inference:task:detail")
                || permissionCodes.contains("api:inference:result:list");
    }

    private String resolveTaskNo(URI uri) {
        String path = uri.getPath();
        if (!StringUtils.hasText(path)) {
            return null;
        }
        String[] parts = path.split("/");
        return parts.length == 0 ? null : parts[parts.length - 1];
    }
}
