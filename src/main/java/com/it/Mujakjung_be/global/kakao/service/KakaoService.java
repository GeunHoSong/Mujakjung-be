
package com.it.Mujakjung_be.global.kakao.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.Mujakjung_be.global.member.entity.MemberEntity;
import com.it.Mujakjung_be.global.member.entity.LoginProvider;
import com.it.Mujakjung_be.global.member.entity.Role;
import com.it.Mujakjung_be.global.member.repository.MemberRepository;
import com.it.Mujakjung_be.global.member.util.JwtUtil;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class KakaoService {

    // 카카오 환경변수 설정
    @Value("${kakao.client-id}")
    private String clientId;

    @Value("${kakao.client-secret}")
    private String clientSecret;

    @Value("${kakao.redirect-uri}")
    private String redirectUri;

    // 회원 저장소 및 공통 JWT 인증
    private final MemberRepository memberRepository;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;

    // [1단계] 인가 코드로 액세스 토큰 발급
    public String getAccessToken(String code) {

        RestTemplate rt = new RestTemplate();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(
                MediaType.APPLICATION_FORM_URLENCODED
        );

        MultiValueMap<String, String> params =
                new LinkedMultiValueMap<>();

        params.add("grant_type", "authorization_code");
        params.add("client_id", clientId);
        params.add("client_secret", clientSecret);
        params.add("redirect_uri", redirectUri);
        params.add("code", code);

        HttpEntity<MultiValueMap<String, String>> request =
                new HttpEntity<>(params, headers);

        ResponseEntity<String> response = rt.exchange(
                "https://kauth.kakao.com/oauth/token",
                HttpMethod.POST,
                request,
                String.class
        );

        try {
            JsonNode root = new ObjectMapper()
                    .readTree(response.getBody());

            String accessToken = root.path("access_token")
                    .asText("");

            if (accessToken.isBlank()) {
                throw new IllegalStateException(
                        "카카오 액세스 토큰 누락"
                );
            }

            return accessToken;

        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "카카오 토큰 발급 실패",
                    e
            );
        }
    }

    // [2단계] 카카오 사용자 정보 조회
    public String getUserInfo(String accessToken) {

        RestTemplate rt = new RestTemplate();

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);

        headers.setContentType(
                MediaType.APPLICATION_FORM_URLENCODED
        );

        HttpEntity<Void> request =
                new HttpEntity<>(headers);

        return rt.exchange(
                "https://kapi.kakao.com/v2/user/me",
                HttpMethod.POST,
                request,
                String.class
        ).getBody();
    }

    // [3단계] 카카오 회원 조회 및 저장
    public MemberEntity saveUser(String userInfo) {

        JsonNode root;

        try {
            root = new ObjectMapper().readTree(userInfo);

        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "카카오 회원 정보 오류",
                    e
            );
        }

        if (root == null || root.isNull()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "카카오 회원 정보 누락"
            );
        }

        String providerId = root.path("id").asText("");

        if (providerId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "카카오 ID 누락"
            );
        }

        // 기존 카카오 회원 조회
        MemberEntity existing = memberRepository
                .findByProviderAndProviderId(
                        LoginProvider.KAKAO,
                        providerId
                )
                .orElse(null);

        // 기존 회원은 그대로 반환
        if (existing != null) {
            log.info("기존 카카오 회원 로그인");
            return existing;
        }

        // 내부 회원 식별용 이메일
        String email =
                "kakao_" + providerId + "@social.invalid";

        // 이메일 중복 검사
        if (memberRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "이미 가입된 이메일입니다."
            );
        }

        // 카카오 프로필 조회
        JsonNode account = root.path("kakao_account");

        String name = account.path("profile")
                .path("nickname")
                .asText("카카오 사용자");

        if (name.isBlank() || name.length() > 30) {
            name = "카카오 사용자";
        }

        // 신규 회원 생성
        MemberEntity member = new MemberEntity();

        member.setEmail(email);
        member.setName(name);
        member.setNickname(name);

        member.setProvider(LoginProvider.KAKAO);
        member.setProviderId(providerId);

        member.setRole(Role.USER);

        // 소셜 로그인 회원 임의 비밀번호 암호화
        member.setPassword(
                passwordEncoder.encode(
                        UUID.randomUUID().toString()
                )
        );

        member.setRegDate(LocalDateTime.now());

        // 동의 여부 기본값
        member.setLocationAgreed(false);
        member.setThirdPartyAgreed(false);

        MemberEntity savedMember =
                memberRepository.save(member);

        log.info("신규 카카오 회원 저장 완료");

        return savedMember;
    }

    // [4단계] 공통 JWT 토큰 발급
    public String createToken(MemberEntity member) {

        return jwtUtil.createToken(
                member.getEmail(),
                member.getId()
        );
    }
}
