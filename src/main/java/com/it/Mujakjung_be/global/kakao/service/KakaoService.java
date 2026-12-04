package com.it.Mujakjung_be.global.kakao.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.Mujakjung_be.global.member.repository.MemberRepository;
import com.it.Mujakjung_be.global.member.util.JwtUtil;
import com.it.Mujakjung_be.global.member.entity.MemberEntity;
import com.it.Mujakjung_be.global.member.entity.LoginProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.UUID;
import com.it.Mujakjung_be.global.member.entity.Role;


import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional // 클래스 전체에 트랜잭션 적용
public class KakaoService {

    private final String REST_API_KEY = "c20fa1e751278dc7d481f42f175401b2";
    private final String REDIRECT_URI = System.getenv().getOrDefault("BACKEND_URL", "http://localhost:8080") + "/auth/kakao/callback";
    private final MemberRepository memberRepository;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;

    // [1단계] 인가 코드로 액세스 토큰 받기
    public String getAccessToken(String code) {
        RestTemplate rt = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-type", "application/x-www-form-urlencoded;charset=utf-8");

        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("grant_type", "authorization_code");
        params.add("client_id", REST_API_KEY);
        params.add("client_secret", System.getenv("KAKAO_CLIENT_SECRET"));
        params.add("redirect_uri", REDIRECT_URI);
        params.add("code", code);

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(params, headers);
        ResponseEntity<String> response = rt.exchange("https://kauth.kakao.com/oauth/token", HttpMethod.POST, request, String.class);

        try {
            return new ObjectMapper().readTree(response.getBody()).get("access_token").asText();
        } catch (Exception e) {
            throw new RuntimeException("카카오 토큰 파싱 실패");
        }
    }

    // [2단계] 액세스 토큰으로 유저 정보 가져오기
    public String getUserInfo(String accessToken) {
        RestTemplate rt = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.add("Authorization", "Bearer " + accessToken);
        headers.add("Content-type", "application/x-www-form-urlencoded;charset=utf-8");

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(headers);
        return rt.exchange("https://kapi.kakao.com/v2/user/me", HttpMethod.POST, request, String.class).getBody();
    }

    public MemberEntity saveUser(String userInfo) {
        JsonNode root;

        try {
            root = new ObjectMapper().readTree(userInfo);
        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "카카오 회원 정보 오류");
        }

        String providerId = root.path("id").asText("");

        if (providerId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "카카오 ID 누락");
        }

        MemberEntity existing = memberRepository
                .findByProviderAndProviderId(
                        LoginProvider.KAKAO, providerId)
                .orElse(null);

        if (existing != null) {
            return existing;
        }

        JsonNode account = root.path("kakao_account");
        String email = "kakao-" + providerId + "@mujakjung.invalid";

        if (memberRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "이미 가입된 이메일입니다. 기존 로그인 방식을 이용해 주세요.");
        }

        String name = account.path("profile")
                .path("nickname").asText("카카오 사용자");

        if (name.isBlank()) {
            name = "카카오 사용자";
        }

        if (name.length() > 30) {
            name = "카카오 사용자";
        }

        MemberEntity member = new MemberEntity();
        member.setEmail(email);
        member.setName(name);
        member.setNickname(name);
        member.setProvider(LoginProvider.KAKAO);
        member.setProviderId(providerId);
        member.setRole(Role.USER);
        member.setPassword(passwordEncoder.encode(
                UUID.randomUUID().toString()));
        member.setRegDate(LocalDateTime.now());
        member.setLocationAgreed(false);
        member.setThirdPartyAgreed(false);

        return memberRepository.save(member);
    }

    public String createToken(MemberEntity member) {
        return jwtUtil.createToken(
                member.getEmail(), member.getId());
    }
}
