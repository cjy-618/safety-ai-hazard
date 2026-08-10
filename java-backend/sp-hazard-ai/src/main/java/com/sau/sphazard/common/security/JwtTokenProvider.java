package com.sau.sphazard.common.security;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sau.sphazard.common.exception.BusinessException;
import com.sau.sphazard.common.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class JwtTokenProvider {

    private static final String ACCESS_TOKEN_TYPE = "access";
    private static final String REFRESH_TOKEN_TYPE = "refresh";
    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final TypeReference<Map<String, Object>> CLAIMS_TYPE = new TypeReference<>() {
    };

    private final JwtProperties properties;
    private final ObjectMapper objectMapper;

    public JwtTokenPair createTokenPair(AuthUser user) {
        String accessToken = createToken(user, ACCESS_TOKEN_TYPE, properties.getAccessTokenTtlSeconds());
        String refreshToken = createToken(user, REFRESH_TOKEN_TYPE, properties.getRefreshTokenTtlSeconds());
        return new JwtTokenPair(accessToken, refreshToken, "Bearer",
                properties.getAccessTokenTtlSeconds(), properties.getRefreshTokenTtlSeconds());
    }

    public AuthUser parseAccessToken(String token) {
        Map<String, Object> claims = parseClaims(token, ACCESS_TOKEN_TYPE);
        AuthUser user = new AuthUser();
        user.setUserId(asLong(claims.get("sub")));
        user.setUsername(asString(claims.get("username")));
        user.setDisplayName(asString(claims.get("displayName")));
        user.setRoleCodes(asStringList(claims.get("roles")));
        user.setPermissionCodes(asStringList(claims.get("permissions")));
        return user;
    }

    public Long parseRefreshTokenUserId(String token) {
        Map<String, Object> claims = parseClaims(token, REFRESH_TOKEN_TYPE);
        return asLong(claims.get("sub"));
    }

    private String createToken(AuthUser user, String type, long ttlSeconds) {
        long now = Instant.now().getEpochSecond();
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sub", user.getUserId());
        payload.put("username", user.getUsername());
        payload.put("displayName", user.getDisplayName());
        payload.put("tokenType", type);
        payload.put("iat", now);
        payload.put("exp", now + ttlSeconds);
        payload.put("jti", UUID.randomUUID().toString().replace("-", ""));
        if (ACCESS_TOKEN_TYPE.equals(type)) {
            payload.put("roles", user.getRoleCodes());
            payload.put("permissions", user.getPermissionCodes());
        }

        String signingInput = base64UrlJson(header) + "." + base64UrlJson(payload);
        return signingInput + "." + base64Url(hmac(signingInput));
    }

    private Map<String, Object> parseClaims(String token, String expectedType) {
        if (!StringUtils.hasText(token)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "登录状态已失效，请重新登录");
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "令牌格式不正确");
        }

        String signingInput = parts[0] + "." + parts[1];
        byte[] expectedSignature = hmac(signingInput);
        byte[] actualSignature;
        try {
            actualSignature = Base64.getUrlDecoder().decode(parts[2]);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "令牌签名不正确");
        }
        if (!MessageDigest.isEqual(expectedSignature, actualSignature)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "令牌签名不正确");
        }

        Map<String, Object> claims;
        try {
            String payloadJson = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            claims = objectMapper.readValue(payloadJson, CLAIMS_TYPE);
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "令牌解析失败");
        }

        if (!expectedType.equals(asString(claims.get("tokenType")))) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "令牌类型不正确");
        }
        Long expiresAt = asLong(claims.get("exp"));
        if (expiresAt == null || expiresAt <= Instant.now().getEpochSecond()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "登录状态已过期，请重新登录");
        }
        return claims;
    }

    private String base64UrlJson(Map<String, Object> data) {
        try {
            return base64Url(objectMapper.writeValueAsBytes(data));
        } catch (Exception ex) {
            throw new IllegalStateException("JWT 序列化失败", ex);
        }
    }

    private String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private byte[] hmac(String input) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            SecretKeySpec keySpec = new SecretKeySpec(properties.getSecret().getBytes(StandardCharsets.UTF_8), HMAC_SHA256);
            mac.init(keySpec);
            return mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("JWT 签名失败", ex);
        }
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private List<String> asStringList(Object value) {
        if (!(value instanceof List<?> values)) {
            return new ArrayList<>();
        }
        return values.stream().map(String::valueOf).toList();
    }
}
