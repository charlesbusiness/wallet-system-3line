package com.wallet.system.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponseSimple<T> {
    private boolean status;
    private String message;
    private T data;

    public static <T> ApiResponseSimple<T> success(String message, T data) {
        return new ApiResponseSimple<>(true, message, data);
    }

    public static <T> ApiResponseSimple<T> failure(String message) {
        return new ApiResponseSimple<>(false, message, null);
    }
}
