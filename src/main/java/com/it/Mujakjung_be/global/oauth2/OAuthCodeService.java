package com.it.Mujakjung_be.global.oauth2;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class OAuthCodeService {

    private static final String SESSION_KEY = "OAUTH_LOGIN_CODE";

    // 인증 코드 유효시간: 60초
    private static final long EXPIRATION_TIME = 60_000L;

    // 인증 코드 정보
    private record OAuthCode(
            String code,
            String token,
            long expiresAt
    ) {}

    // 1. 일회용 인증 코드 발급
    public String createCode(String token, HttpSession session) {

        String code = UUID.randomUUID().toString();

        OAuthCode oauthCode = new OAuthCode(
                code,
                token,
                System.currentTimeMillis() + EXPIRATION_TIME
        );

        synchronized (session) {
            session.setAttribute(SESSION_KEY, oauthCode);
        }

        return code;
    }

    // 2. 인증 코드 검증 및 JWT 반환
    public String exchangeCode(String code, HttpSession session) {

        if (code == null || code.isBlank() || session == null) {
            return null;
        }

        synchronized (session) {

            OAuthCode oauthCode =
                    (OAuthCode) session.getAttribute(SESSION_KEY);

            if (oauthCode == null) {
                return null;
            }

            // 유효시간 확인
            if (System.currentTimeMillis() >= oauthCode.expiresAt()) {
                session.removeAttribute(SESSION_KEY);
                return null;
            }

            // 인증 코드 일치 여부 확인
            if (!oauthCode.code().equals(code)) {
                return null;
            }

            // 사용한 인증 코드 삭제
            session.removeAttribute(SESSION_KEY);

            return oauthCode.token();
        }
    }
}