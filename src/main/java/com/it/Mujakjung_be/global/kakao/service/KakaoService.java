package com.it.Mujakjung_be.global.kakao.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.Mujakjung_be.global.member.repository.MemberRepository;
import com.it.Mujakjung_be.global.member.util.JwtProvider;
import com.it.Mujakjung_be.global.user.entity.User;
import com.it.Mujakjung_be.global.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.beans.factory.annotation.Value;
import com.it.Mujakjung_be.global.member.entity.MemberEntity;
import com.it.Mujakjung_be.global.member.entity.LoginProvider;
import com.it.Mujakjung_be.global.member.util.JwtUtil;
import com.it.Mujakjung_be.global.member.entity.Role;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional // 클래스 전체에 트랜잭션 적용
public class KakaoService {

    @Value("${kakao.client-id}")
    private String clientId;
    @Value("${kakao.client-secret}")
    private String clientSecret;
    @Value("${kakao.redirect-uri}")
    private String redirectUri;
    private final UserRepository userRepository; // User 관련 저장소
    private final JwtProvider jwtProvider;
    private final MemberRepository repository;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder encoder;


    // [1단계] 인가 코드로 액세스 토큰 받기
    // [1단계] 인가 코드로 액세스 토큰 받기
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
            return new ObjectMapper()
                    .readTree(response.getBody())
                    .get("access_token")
                    .asText();
        } catch (Exception e) {
            throw new RuntimeException("카카오 토큰 파싱 실패", e);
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

    // [3단계] 유저 DB 저장 (이미 있으면 패스)
    // [3단계] 카카오 회원 DB 저장
    public void saveUser(String userInfo) {
        try {
            JsonNode root = new ObjectMapper().readTree(userInfo);
            String kakaoId = root.get("id").asText();

            // 기존 카카오 회원 조회
            if (repository.findByProviderAndProviderId(
                    LoginProvider.KAKAO, kakaoId).isPresent()) {
                log.info("이미 가입된 카카오 회원입니다.");
                return;
            }

            // 신규 카카오 회원 생성
            MemberEntity member = new MemberEntity();

            member.setProvider(LoginProvider.KAKAO);
            member.setProviderId(kakaoId);

            // 내부 회원 식별용 이메일
            member.setEmail("kakao_" + kakaoId + "@social.invalid");

            // 임의 비밀번호 암호화
            member.setPassword(
                    encoder.encode(UUID.randomUUID().toString())
            );

            member.setName("카카오 회원");
            member.setRole(Role.USER);
            member.setRegDate(LocalDateTime.now());

            // 동의 여부 기본값
            member.setLocationAgreed(false);
            member.setThirdPartyAgreed(false);

            repository.save(member);

            log.info("카카오 회원 저장 완료");

        } catch (Exception e) {
            log.error("카카오 회원 저장 실패", e);
            throw new RuntimeException("카카오 회원 저장 실패", e);
        }
    }


    // [4단계] 토큰 생성
    public String createToken(String userInfo) {
        try {
            JsonNode root = new ObjectMapper().readTree(userInfo);
            String kakaoId = root.get("id").asText();

            // 카카오 회원 조회
            MemberEntity member = repository
                    .findByProviderAndProviderId(
                            LoginProvider.KAKAO, kakaoId
                    )
                    .orElseThrow(() ->
                            new RuntimeException("카카오 회원을 찾을 수 없습니다.")
                    );

            // 공통 JWT 토큰 발급
            return jwtUtil.createToken(
                    member.getEmail(),
                    member.getId()
            );

        } catch (Exception e) {
            log.error("카카오 JWT 토큰 생성 실패", e);
            throw new RuntimeException("토큰 생성 실패", e);
        }
    }
}