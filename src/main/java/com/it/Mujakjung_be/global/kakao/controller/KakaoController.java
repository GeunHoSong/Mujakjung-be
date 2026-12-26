
package com.it.Mujakjung_be.global.kakao.controller;

import com.it.Mujakjung_be.global.kakao.service.KakaoService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class KakaoController {

    private final KakaoService service;

    // 카카오 Client ID
    @Value("${kakao.client-id}")
    private String clientId;

    // 카카오 콜백 주소
    @Value("${kakao.redirect-uri}")
    private String redirectUri;

    // 카카오 로그인 콜백
    @GetMapping("/kakao/callback")
    public void kakaoCallback(
            @RequestParam(value = "code", required = false) String code,
            HttpServletResponse response
    ) throws IOException {

        // 프론트엔드 주소
        String frontendUrl = System.getenv()
                .getOrDefault("FRONTEND_URL", "http://localhost:5173");

        // 인가 코드가 없는 경우
        if (code == null || code.isBlank()) {
            response.sendRedirect(frontendUrl + "/");
            return;
        }

        // 1. 인가 코드로 카카오 Access Token 발급
        String accessToken = service.getAccessToken(code);

        // 2. 카카오 사용자 정보 조회
        String userInfo = service.getUserInfo(accessToken);

        // 3. 회원 정보 저장 및 JWT 발급
        String jwtToken = service.createToken(
                service.saveUser(userInfo)
        );

        // 4. 프론트엔드 로그인 콜백으로 이동
        String callbackUrl = UriComponentsBuilder
                .fromUriString(frontendUrl)
                .path("/login/oauth2/code/kakao")
                .queryParam("token", jwtToken)
                .build()
                .encode()
                .toUriString();

        response.sendRedirect(callbackUrl);
    }

    // 카카오 로그인 요청
    @GetMapping("/kakao")
    public void kakaoLogin(
            HttpServletResponse response
    ) throws IOException {

        String kakaoUrl = UriComponentsBuilder
                .fromUriString("https://kauth.kakao.com/oauth/authorize")
                .queryParam("client_id", clientId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("response_type", "code")
                .build()
                .encode()
                .toUriString();

        response.sendRedirect(kakaoUrl);
    }
}
