package com.it.Mujakjung_be.global.member.util;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import com.it.Mujakjung_be.global.member.entity.MemberEntity;
import com.it.Mujakjung_be.global.member.repository.MemberRepository;

import java.io.IOException;

@Component
@Slf4j
public class JwtFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final UserDetailsService service;
    private final MemberRepository repository;

    public JwtFilter(JwtUtil jwtUtil, UserDetailsService service, MemberRepository repository){
        this.jwtUtil = jwtUtil;
        this.service = service;
        this.repository = repository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();

        // [인증 제외 경로] 로그인을 하지 않아도 접근해야 하는 API, 소셜 로그인/회원가입, 그리고 챗봇 경로는 필터 검증 패스
        if (path.equals("/login")
                || path.startsWith("/auth/")
                || path.startsWith("/oauth2/")
                || path.startsWith("/api/member/login")
                || path.startsWith("/api/member/join")
                || path.equals("/api/chat")) { // 👈 챗봇 경로 예외 처리 추가 완료!

            filterChain.doFilter(request, response);
            return;
        }

        // [토큰 확인] 프론트엔드에서 보낸 Authorization 헤더를 가져옴
        String authorization = request.getHeader("Authorization");
        log.info("[jwtFilter] 요청 경로 {}", path);

        // [토큰 검증 프로세스]
        if (authorization != null && authorization.startsWith("Bearer ")) {
            String token = authorization.substring(7); // "Bearer " 부분 제거하고 순수 토큰만 추출

            try {
                if (jwtUtil.validateToken(token)) { // 토큰이 유효한지 검증
                    String email = jwtUtil.getEmail(token);
                    Long memberId = jwtUtil.getMemberId(token);
                    // DB 에서 회원 정보 조회
                    MemberEntity member = repository.findByEmail(email).orElseThrow(()-> new IllegalArgumentException("존재 하지 않은 회원"));
                    // 회원 고유 번호 조회
                    if(memberId == null || !memberId.equals(member.getId())){
                        throw new IllegalArgumentException("유효하지 않은 회원 정보");
                    }
                    UserDetails userDetails = service.loadUserByUsername(email);

                    // 인증 객체를 생성하여 SecurityContext에 저장
                    UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                    SecurityContextHolder.getContext().setAuthentication(auth);

                    log.info("▶ [JwtFilter] 인증 성공! 사용자: {}", email);
                } else {
                    SecurityContextHolder.clearContext();
                    log.warn("▶ [JwtFilter] 토큰 검증 실패!");
                }
            } catch (Exception e) {
                SecurityContextHolder.clearContext();

                log.error("[JwtFilter] 인증 실패 유형: {}",
                        e.getClass().getSimpleName());
            }
        } else {
            log.warn("▶ [JwtFilter] 헤더에 토큰이 없습니다.");
        }

        filterChain.doFilter(request, response);
    }
}