
package com.it.Mujakjung_be.global.config;

import com.it.Mujakjung_be.global.member.util.JwtFilter;

import lombok.RequiredArgsConstructor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;

/**
 * Spring Security 설정 클래스
 *
 * 주요 역할
 * 1. JWT 인증 설정
 * 2. 관리자, 상담사, 회원 접근 권한 구분
 * 3. 베타 기간 소셜 로그인 접근 제어
 * 4. CORS 설정
 * 5. 비밀번호 암호화 설정
 *
 * 무료 베타 운영 정책
 * - 일반 로그인: 활성화
 * - 카카오 로그인: 활성화
 * - 네이버 로그인: 임시 비활성화
 * - 구글 로그인: 임시 비활성화
 */
@Configuration
@EnableWebSecurity(debug = false)
@RequiredArgsConstructor
@EnableMethodSecurity
public class SecurityConfig {

    // JWT 토큰을 검사하는 필터
    private final JwtFilter jwtFilter;

    // 권한이 부족한 경우 403 처리
    private final AccessDeniedHandler accessDeniedHandler;

    // 인증되지 않은 경우 401 처리
    private final UnauthorizedHandler unauthorizedHandler;


    /**
     * 1. 비밀번호 암호화 설정
     *
     * BCryptPasswordEncoder:
     * 회원 비밀번호를 안전하게 해시 처리
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }


    /**
     * 2. HTTP 보안 설정
     *
     * SecurityFilterChain:
     * 요청 URL별 인증 및 권한을 검사
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        http
                // ① React와 Spring Boot 간 CORS 설정
                .cors(cors ->
                        cors.configurationSource(corsConfigurationSource())
                )

                // ② REST API에서 CSRF 보호 비활성화
                // JWT 기반 API 요청을 전제로 한 설정
                .csrf(csrf -> csrf.disable())

                // ③ JWT 기반 무상태 인증 설정
                // Spring Security 인증 정보를 세션에 저장하지 않음
                // 카카오 OAuth 인증용 임시 세션은 별도로 사용
                .sessionManagement(sm ->
                        sm.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                // ④ URL별 접근 권한 설정
                .authorizeHttpRequests(auth -> auth

                        /*
                         * [베타 기간 소셜 로그인 차단]
                         *
                         * 구글·네이버 로그인 보안 개선 완료 전까지
                         * 백엔드 접근을 임시 차단
                         *
                         * 공개 API 설정보다 먼저 검사해야 함
                         */
                        .requestMatchers(
                                "/auth/naver",
                                "/auth/naver/**",
                                "/auth/google",
                                "/auth/google/**",
                                "/oauth2/**",
                                "/login/oauth2/**"
                        ).denyAll()

                        /*
                         * [공개 API]
                         * 로그인하지 않은 사용자도 접근 가능
                         */
                        .requestMatchers(
                                "/",

                                // 일반 회원가입 및 로그인
                                "/api/member/join",
                                "/api/member/login",

                                // 서버 상태 확인
                                "/api/health",

                                // WebSocket 연결 경로
                                "/ws/chat",

                                // 카카오 로그인 및 인증 코드 교환
                                "/auth/kakao/**",

                                // 검색 및 공개 기능
                                "/api/search/**",
                                "/api/comment/**",
                                "/api/member/display/**",
                                "/api/email/**",
                                "/api/inquiry",

                                // 기존 AI 상담
                                "/api/chat",

                                // 기존 공개 기능
                                "/api/bookmarks/**",
                                "/api/member/check-nickname",

                                // 기타 공개 경로
                                "/error",
                                "/favicon.ico",
                                "/.well-known/**"
                        ).permitAll()

                        /*
                         * [여행 상품 공개 조회]
                         *
                         * GET 요청은 누구나 가능
                         * POST, PUT, PATCH, DELETE는 별도 검사
                         */
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/travels/**"
                        ).permitAll()

                        /*
                         * [여행 상품 변경]
                         *
                         * 등록, 수정, 삭제는 관리자만 가능
                         */

                        // 여행 상품 등록
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/travels/**"
                        ).hasAuthority("ROLE_ADMIN")

                        // 여행 상품 수정
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/travels/**"
                        ).hasAuthority("ROLE_ADMIN")

                        // 여행 상품 부분 수정
                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/api/travels/**"
                        ).hasAuthority("ROLE_ADMIN")

                        // 여행 상품 삭제
                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/travels/**"
                        ).hasAuthority("ROLE_ADMIN")

                        /*
                         * [게시판 및 공지사항 조회]
                         *
                         * GET 요청은 로그인 없이 접근 가능
                         */
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/board/**",
                                "/api/notice/**"
                        ).permitAll()

                        /*
                         * [관리자 권한]
                         *
                         * ROLE_ADMIN만 접근 가능
                         */

                        // 공지사항 등록
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/notice/save"
                        ).hasAuthority("ROLE_ADMIN")

                        // 공지사항 수정
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/notice/update/**"
                        ).hasAuthority("ROLE_ADMIN")

                        // 공지사항 삭제
                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/notice/delete/**"
                        ).hasAuthority("ROLE_ADMIN")

                        // 관리자 전용 API
                        .requestMatchers(
                                "/api/admin/**"
                        ).hasAuthority("ROLE_ADMIN")

                        /*
                         * [상담사 권한]
                         *
                         * ROLE_AGENT만 접근 가능
                         * 상담사 전용 REST API에 적용
                         */
                        .requestMatchers(
                                "/api/agent/**"
                        ).hasAuthority("ROLE_AGENT")

                        /*
                         * [일반 회원 기능]
                         *
                         * 로그인한 사용자만 접근 가능
                         */

                        // 게시글 등록
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/board/**"
                        ).authenticated()

                        // 게시글 수정
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/board/**"
                        ).authenticated()

                        // 게시글 삭제
                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/board/**"
                        ).authenticated()

                        // 마이페이지 및 저장된 여행 일정
                        .requestMatchers(
                                "/api/mypage/**"
                        ).authenticated()

                        /*
                         * [기타 요청]
                         *
                         * 위 조건에 해당하지 않으면
                         * 로그인한 사용자만 접근 가능
                         */
                        .anyRequest().authenticated()
                )

                // ⑤ 기본 로그인 폼 비활성화
                .formLogin(form -> form.disable())

                // ⑥ HTTP Basic 인증 비활성화
                .httpBasic(basic -> basic.disable())

                // ⑦ 베타 기간 구글·네이버 OAuth2 로그인 비활성화
                // 카카오 로그인은 KakaoController에서 별도로 처리
                // 보안 개선 완료 후 OAuth2 로그인 다시 활성화 예정
                .oauth2Login(oauth2 -> oauth2.disable())

                // ⑧ JWT 필터 등록
                .addFilterBefore(
                        jwtFilter,
                        UsernamePasswordAuthenticationFilter.class
                )

                // ⑨ 인증 및 권한 예외 처리
                .exceptionHandling(ex -> ex

                        // 인증되지 않은 사용자: 401
                        .authenticationEntryPoint(
                                unauthorizedHandler
                        )

                        // 권한이 없는 사용자: 403
                        .accessDeniedHandler(
                                accessDeniedHandler
                        )
                );

        return http.build();
    }


    /**
     * 3. CORS 설정
     *
     * React 개발 서버 및 운영 서버와
     * Spring Boot 서버 간 HTTP 요청을 허용
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration config = new CorsConfiguration();

        // ① 허용할 React 서버 주소
        config.setAllowedOriginPatterns(
                Arrays.asList(
                        "http://localhost:5173",
                        "https://mujakjung.com"
                )
        );

        // ② 허용할 HTTP 메서드
        config.setAllowedMethods(
                Arrays.asList(
                        "GET",
                        "POST",
                        "PUT",
                        "PATCH",
                        "DELETE",
                        "OPTIONS"
                )
        );

        // ③ 허용할 요청 헤더
        config.setAllowedHeaders(
                Arrays.asList(
                        "Authorization",
                        "Content-Type",
                        "Accept"
                )
        );

        // ④ 자격증명 포함 요청 허용
        // 카카오 일회용 인증 코드 교환 시 세션 쿠키 사용
        config.setAllowCredentials(true);

        // ⑤ 모든 API 경로에 CORS 설정 적용
        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", config);

        return source;
    }
}
