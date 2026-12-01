package com.it.Mujakjung_be.global.member.service;


import com.it.Mujakjung_be.global.member.dto.*;
import com.it.Mujakjung_be.global.member.entity.MemberEntity;
import com.it.Mujakjung_be.global.member.entity.Role;
import com.it.Mujakjung_be.global.member.repository.MemberRepository;
import com.it.Mujakjung_be.global.member.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.access.prepost.PreAuthorize;
import com.it.Mujakjung_be.global.board.repository.BoardRepository;
import com.it.Mujakjung_be.global.comment.repository.CommentRepository;
import com.it.Mujakjung_be.global.bookmark.repository.BookmarkRepository;
import com.it.Mujakjung_be.global.mypage.repository.MyPageRepository;
import com.it.Mujakjung_be.global.travel.repository.TravelPlanRepository;
import com.it.Mujakjung_be.global.inquiry.repository.InquiryRepository;
import com.it.Mujakjung_be.global.member.entity.LoginProvider;

import java.util.List;
import java.util.Optional;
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

    public void save(JoinRequest request, MultipartFile profileImage){
        if (repository.existsByEmail(request.getEmail())){
            throw new IllegalArgumentException("이미 가입된 이메일 입니다");
        }

        MemberEntity member = new MemberEntity();
        member.setEmail(request.getEmail());
        member.setPassword(encoder.encode(request.getPassword()));
        member.setName(request.getName());
        member.setPhone(request.getPhone());
        member.setGender(request.getGender());
        member.setNickname(request.getNickname());

        // 만약 MemberEntity에 setZipcode 나 별도의 주소 필드 세터가 있다면 아래처럼 각각 세팅해주세요.
        // 혹은 Address 객체 생성자가 따로 있다면 그에 맞추어 넣어주면 됩니다.
        // 예시:
        // member.setZipcode(request.getZipcode());
        // member.setAddress(request.getAddress());
        // member.setDetailAddress(request.getDetailAddress());

        member.setRole(Role.USER);
        member.setProvider(LoginProvider.LOCAL);
        member.setLocationAgreed(request.isLocationAgreed());
        member.setThirdPartyAgreed(request.isThirdPartyAgreed());

        if (profileImage != null && !profileImage.isEmpty() ){
            String originFileName  = profileImage.getOriginalFilename();
            member.setProfileTmg(originFileName);
        }

        repository.save(member);
    }

    public LoginResponse login(LoginRequest request){
        // repository 오타 수정
        MemberEntity en = repository.findByEmail(request.getEmail())
                .orElseThrow(() -> new IllegalArgumentException(
                        "이메일 또는 비밀번호를 찾을 수 없습니다"));

        if (!encoder.matches(request.getPassword(), en.getPassword())) {
            throw new IllegalArgumentException(
                    "이메일 또는 비밀번호를 찾을 수 없습니다");
        }

        // 이메일과 회원 고유 번호로 JWT 생성
        String token = jwtUtil.createToken(en.getEmail(), en.getId());

        return new LoginResponse(token, en.getRole().name(), en.getName());
    }


    @Transactional
    public void updateProfile(String email, ProfileRequest request){
        // repository 오타 수정
        MemberEntity member = repository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다"));

        if (request.getNickname() != null) member.setNickname(request.getNickname());
        if (request.getBio() != null) member.setBio(request.getBio());
        if (request.getProfileTmgUrl() != null) member.setProfileTmg(request.getProfileTmgUrl());

    }


    public List<MemberResponse> findAllMembersForAdmin() {
        // repository 오타 수정
        List<MemberEntity> all = repository.findAll();

        // 람다식 괄호 추가 또는 타입 생략 (m -> 로 변경)
        return all.stream().map(m -> new MemberResponse(
                m.getId(),
                m.getName(),
                m.getEmail(),
                m.getRole().name(),
                ""
        )).toList();
    }

    public List<MemberResponse> finllAll(){
        List<MemberEntity> members  = repository.findAll();

        return members.stream().map(MemberResponse::new).collect(Collectors.toList());
    }

    public Boolean isNicknameDuplicate(String nickname) {
        // 닉네임이 존재하면 true이므로, '!'(not)을 붙여서 '중복되지 않았다'는 의미(false)로 리턴하거나
        // 혹은 컨트롤러와 맞추어 명확하게 처리합니다.
        return repository.existsByNickname(nickname);
    }
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public void assignAgentRole(Long memberId) {
        MemberEntity entity = repository.findById(memberId).orElseThrow(() -> new IllegalArgumentException("회원을 찾을 수 없습니다"));
        if(entity.getRole() == Role.ADMIN){
            throw  new IllegalArgumentException("관리자 계정으로 상담사로 변경할 수 없습니다");
        }
        entity.setRole(Role.AGENT);
    }

    @Transactional
    public void withdraw(String email, String password){
        // 로그인된 회원 조회
        MemberEntity member = repository.findByEmail(email).orElseThrow(()-> new IllegalArgumentException("회원을 찾을 수 없습니다"));
       // 비빌 번호 확인
        if(password == null || password.isBlank()  || !encoder.matches(password, member.getPassword())){
            throw new IllegalArgumentException("비밀 번호가 일치 하지 않습니다 ");
        }
        // 관리자 계정 탈퇴 방지
        if(member.getRole() == Role.ADMIN){
            throw new IllegalArgumentException("관리자 계정을 탈퇴 할 수 없습니다");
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