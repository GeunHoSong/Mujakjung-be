package com.it.Mujakjung_be.global.oauth2;

import com.it.Mujakjung_be.global.member.entity.MemberEntity;
import com.it.Mujakjung_be.global.member.repository.MemberRepository;
import com.it.Mujakjung_be.global.member.util.JwtUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import com.it.Mujakjung_be.global.member.entity.LoginProvider;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;

import java.io.IOException;
import java.lang.reflect.Member;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class OAth2SuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final JwtUtil jwtUtil;
    private final MemberRepository memberRepository;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication) throws IOException, ServletException {
        OAuth2User oAuth2User = (OAuth2User) authentication.getPrincipal();
        Map<String, Object> attributes = oAuth2User.getAttributes();

        String email = null;
        String name = null;
        String providerId = null;
        LoginProvider provider = null;

        // 1. 구글 로그인 구조 확인
        if (attributes.containsKey("email")) {
            email = (String) attributes.get("email");
            name = (String) attributes.get("name");
            provider = LoginProvider.GOOGLE;
            providerId = (String) attributes.get("sub");
        }
        // 2. 카카오 로그인 구조 확인 (kakao_account)
        else if (attributes.containsKey("kakao_account")) {
            Map<String, Object> kakaoAccount = (Map<String, Object>) attributes.get("kakao_account");
            email = (String) kakaoAccount.get("email");

            Map<String, Object> properties = (Map<String, Object>) attributes.get("properties");
            if (properties != null) {
                name = (String) properties.get("nickname");
            }
        }
        // 3. 네이버 로그인 구조 확인 (response)
        else if (attributes.containsKey("response")) {
            Map<String, Object> responseMap = (Map<String, Object>) attributes.get("response");
            email = (String) responseMap.get("email");
            name = (String) responseMap.get("name");
            provider = LoginProvider.NAVER;
            providerId = (String) responseMap.get("id");
        }

        log.debug("[OAuth2SuccessHandler] 소셜 로그인 정보 확인 ");

        if (email == null) {
            log.error("▶ [OAuth2SuccessHandler] 소셜 로그인 실패: 이메일 정보를 가져오지 못했습니다.");
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "소셜 로그인에서 이메일 정보를 제공하지 않았습니다.");
            return;
        }

        // DB에서 회원의 최신 권한 조회
        if(provider == null || providerId == null || providerId.isBlank()){
            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED, "유호하지 않은 소셜 로그인 정보"
            );
        }
        MemberEntity member = memberRepository.findByProviderAndProviderId(provider, providerId).orElse(null);
        // 회원 정보가 없으면 토큰 발급 차단
        if(member == null || member.getRole() == null){
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED,"회원을 찾을 수 없습니다");
            return;
        }

        // 회원 권환 조회
        String role = member.getRole().name();
        // jwt 토큰 생성
        String token = jwtUtil.createToken(member.getEmail(), member.getId());
        // 한글 이름으로 인한 헤더 인코딩 에러 방지를 위해 name은 제외하고 token과 role만 전달
        String redirectUrl = UriComponentsBuilder.fromUriString(System.getenv().getOrDefault("FRONTEND_URL", "http://localhost:5173") + "/login")
                .queryParam("token", token)
                .queryParam("role", role)
                .build().toUriString();

        getRedirectStrategy().sendRedirect(request, response, redirectUrl);
    }
}