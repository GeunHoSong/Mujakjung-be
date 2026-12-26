package com.it.Mujakjung_be.global.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {

    // 잘못된 요청
    BAD_REQUEST(
            HttpStatus.BAD_REQUEST,
            "잘 못된 요청입니다"
    ),

    // 중복 이메일 가입
    DUPLICATE_EMAIL(
            HttpStatus.BAD_REQUEST,
            "이미 가입된 이메일 입니다"
    );

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }
}

