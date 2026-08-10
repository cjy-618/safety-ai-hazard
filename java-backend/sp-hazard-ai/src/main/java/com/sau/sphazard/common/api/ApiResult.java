package com.sau.sphazard.common.api;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiResult<T> {

    public static final int SUCCESS_CODE = 1;
    public static final int ERROR_CODE = 0;

    private int code;
    private String msg;
    private T data;

    public static <T> ApiResult<T> success() {
        return new ApiResult<>(SUCCESS_CODE, null, null);
    }

    public static <T> ApiResult<T> success(T data) {
        return new ApiResult<>(SUCCESS_CODE, null, data);
    }

    public static <T> ApiResult<T> fail(String msg) {
        return new ApiResult<>(ERROR_CODE, msg, null);
    }

    public static <T> ApiResult<T> fail(int code, String msg) {
        return new ApiResult<>(code, msg, null);
    }
}
