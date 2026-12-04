package com.it.Mujakjung_be.global.member.service;

import com.it.Mujakjung_be.global.member.dto.*;
import com.it.Mujakjung_be.global.member.entity.MemberEntity;
import com.it.Mujakjung_be.global.member.entity.Role;
import com.it.Mujakjung_be.global.member.entity.LoginProvider;
import com.it.Mujakjung_be.global.member.repository.MemberRepository;
import com.it.Mujakjung_be.global.member.util.JwtUtil;

import com.it.Mujakjung_be.global.exception.CustomException;
import com.it.Mujakjung_be.global.exception.ErrorCode;

import com.it.Mujakjung_be.global.board.repository.BoardRepository;
import com.it.Mujakjung_be.global.comment.repository.CommentRepository;
import com.it.Mujakjung_be.global.bookmark.repository.BookmarkRepository;
import com.it.Mujakjung_be.global.mypage.repository.MyPageRepository;
import com.it.Mujakjung_be.global.travel.repository.TravelPlanRepository;
import com.it.Mujakjung_be.global.inquiry.repository.InquiryRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository repository;
    private final PasswordEncoder encoder;
    private final JwtUtil jwtUtil;
    private final BoardRepository boardRepository;
    private final CommentRepository commentRepository;
    private final BookmarkRepository bookmarkRepository;
    private final MyPageRepository myPageRepository;
    private final TravelPlanRepository travelPlanRepository;
    private final InquiryRepository inquiryRepository;

    /**
     * 1. 회원가입
     */
    public void save(JoinRequest request, MultipartFile profileImage) {

        // 이메일 중복 확인
        if (repository.existsByEmail(request.getEmail())) {
            throw new CustomException(ErrorCode.DUPLICATE_EMAIL);
        }

        // 회원 정보 생성
        MemberEntity member = new MemberEntity();

        member.setEmail(request.getEmail());
        member.setPassword(encoder.encode(request.getPassword()));
        member.setName(request.getName());
        member.setPhone(request.getPhone());
        member.setGender(request.getGender());
        member.setNickname(request.getNickname());

        // 일반 회원 권한 설정
        member.setRole(Role.USER);

        // 일반 로그인 회원 구분
        member.setProvider(LoginProvider.LOCAL);

        // 개인정보 동의 여부
        member.setLocationAgreed(request.isLocationAgreed());
        member.setThirdPartyAgreed(request.isThirdPartyAgreed());

        // 프로필 이미지 파일명 저장
        if (profileImage != null && !profileImage.isEmpty()) {

            String originFileName = profileImage.getOriginalFilename();

            member.setProfileTmg(originFileName);
        }

        // 회원 정보 DB 저장
        repository.save(member);
    }

    /**
     * 2. 로그인
     */
    public LoginResponse login(LoginRequest request) {

        // 이메일로 회원 조회
        MemberEntity en = repository.findByEmail(request.getEmail())
                .orElseThrow(() -> new IllegalArgumentException(
                        "이메일 또는 비밀번호를 찾을 수 없습니다"
                ));

        // 비밀번호 확인
        if (!encoder.matches(request.getPassword(), en.getPassword())) {

            throw new IllegalArgumentException(
                    "이메일 또는 비밀번호를 찾을 수 없습니다"
            );
        }

        // JWT 토큰 생성
        String token = jwtUtil.createToken(
                en.getEmail(),
                en.getId()
        );

        return new LoginResponse(
                token,
                en.getRole().name(),
                en.getName()
        );
    }

    /**
     * 3. 프로필 수정
     */
    @Transactional
    public void updateProfile(String email, ProfileRequest request) {

        MemberEntity member = repository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException(
                        "사용자를 찾을 수 없습니다"
                ));

        // 닉네임 수정
        if (request.getNickname() != null) {
            member.setNickname(request.getNickname());
        }

        // 자기소개 수정
        if (request.getBio() != null) {
            member.setBio(request.getBio());
        }

        // 프로필 이미지 수정
        if (request.getProfileTmgUrl() != null) {
            member.setProfileTmg(request.getProfileTmgUrl());
        }
    }

    /**
     * 4. 관리자용 전체 회원 조회
     */
    public List<MemberResponse> findAllMembersForAdmin() {

        List<MemberEntity> all = repository.findAll();

        return all.stream().map(m -> new MemberResponse(
                m.getId(),
                m.getName(),
                m.getEmail(),
                m.getRole().name(),
                ""
        )).toList();
    }

    /**
     * 5. 전체 회원 조회
     */
    public List<MemberResponse> finllAll() {

        List<MemberEntity> members = repository.findAll();

        return members.stream()
                .map(MemberResponse::new)
                .collect(Collectors.toList());
    }

    /**
     * 6. 닉네임 중복 확인
     */
    public Boolean isNicknameDuplicate(String nickname) {

        return repository.existsByNickname(nickname);
    }

    /**
     * 7. 상담사 권한 부여
     */
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public void assignAgentRole(Long memberId) {

        MemberEntity entity = repository.findById(memberId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "회원을 찾을 수 없습니다"
                ));

        // 관리자 계정은 상담사로 변경 불가
        if (entity.getRole() == Role.ADMIN) {

            throw new IllegalArgumentException(
                    "관리자 계정으로 상담사로 변경할 수 없습니다"
            );
        }

        entity.setRole(Role.AGENT);
    }

    /**
     * 8. 회원 탈퇴
     */
    @Transactional
    public void withdraw(String email, String password) {

        // 로그인된 회원 조회
        MemberEntity member = repository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException(
                        "회원을 찾을 수 없습니다"
                ));

        // 비밀번호 확인
        if (password == null
                || password.isBlank()
                || !encoder.matches(password, member.getPassword())) {

            throw new IllegalArgumentException(
                    "비밀 번호가 일치 하지 않습니다 "
            );
        }

        // 관리자 계정 탈퇴 방지
        if (member.getRole() == Role.ADMIN) {

            throw new IllegalArgumentException(
                    "관리자 계정을 탈퇴 할 수 없습니다"
            );
        }

        Long memberId = member.getId();

        // 게시글 작성자 익명화
        boardRepository.anonymizeByMemberId(memberId);

        // 댓글 작성자 익명화
        commentRepository.anonymizeByMemberId(memberId);

        // 북마크 삭제
        bookmarkRepository.deleteByMemberId(memberId);

        // 마이페이지 삭제
        myPageRepository.deleteByMember_Id(memberId);

        // 여행 일정 삭제
        travelPlanRepository.deleteByMemberId(memberId);

        // 문의 내역 삭제
        inquiryRepository.deleteByEmail(email);

        // 회원 정보 삭제
        repository.delete(member);
    }
}