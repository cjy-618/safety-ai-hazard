package com.sau.sphazard.common.security;

public final class AuthContext {

    private static final ThreadLocal<AuthUser> HOLDER = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(AuthUser user) {
        HOLDER.set(user);
    }

    public static AuthUser get() {
        return HOLDER.get();
    }

    public static String currentUsername(String defaultUsername) {
        AuthUser user = get();
        if (user == null || user.getUsername() == null || user.getUsername().isBlank()) {
            return defaultUsername;
        }
        return user.getUsername();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
