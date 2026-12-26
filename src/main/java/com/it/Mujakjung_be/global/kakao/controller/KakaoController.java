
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
import com.it.Mujakjung_be.global.oauth2.OAuthCodeService;

import java.io.IOException;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.http.ResponseEntity;
import java.util.Map;
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class KakaoController {

    private final KakaoService service;
    private final OAuthCodeService oAuthCodeService;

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
            @RequestParam(value = "state", required = false) String state,
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        // 프론트엔드 주소
        String frontendUrl = System.getenv()
                .getOrDefault("FRONTEND_URL", "http://localhost:5173");
        // OAuth state 검증
        HttpSession session = request.getSession(false);

        String savedState = session == null
                ? null
                : (String) session.getAttribute("KAKAO_OAUTH_STATE");

        // 사용한 state 삭제 (재사용 방지)
        if (session != null) {
            session.removeAttribute("KAKAO_OAUTH_STATE");
        }

        // state가 없거나 일치하지 않으면 로그인 차단
        if (state == null || savedState == null
                || !savedState.equals(state)) {

            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid OAuth state"
            );
            return;
        }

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

        // 일회용 인증코드 발급
        request.changeSessionId();
        String loginCode  = oAuthCodeService.createCode(
                jwtToken,
                session
        );

        // 4. 프론트엔드 로그인 콜백으로 이동
        String callbackUrl = UriComponentsBuilder
                .fromUriString(frontendUrl)
                .path("/login/oauth2/code/kakao")
                .queryParam("code", loginCode)
                .build()
                .encode()
                .toUriString();

        response.sendRedirect(callbackUrl);
    }
    // 일회용 인증 코드를 JWT로 교환
    @PostMapping("/kakao/exchange")
    public ResponseEntity<?> exchangeCode(
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {

        String code = body.get("code");

        HttpSession session = request.getSession(false);

        String token = oAuthCodeService.exchangeCode(
                code,
                session
        );

        if (token == null) {
            return ResponseEntity.status(401)
                    .body(Map.of(
                            "message", "유효하지 않거나 만료된 인증 코드입니다."
                    ));
        }

        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .body(Map.of("token", token));
    }

    // 카카오 로그인 요청
    // 카카오 로그인 요청
    @GetMapping("/kakao")
    public void kakaoLogin(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        // 1. 랜덤 state 생성
        String state = UUID.randomUUID().toString();

        // 2. 세션에 state 저장
        HttpSession session = request.getSession(true);
        session.setAttribute("KAKAO_OAUTH_STATE", state);

        // 3. 카카오 로그인 URL 생성
        String kakaoUrl = UriComponentsBuilder
                .fromUriString("https://kauth.kakao.com/oauth/authorize")
                .queryParam("client_id", clientId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("response_type", "code")
                .queryParam("state", state)
                .build()
                .encode()
                .toUriString();

        // 4. 카카오 로그인 페이지로 이동
        response.sendRedirect(kakaoUrl);
    }
}
