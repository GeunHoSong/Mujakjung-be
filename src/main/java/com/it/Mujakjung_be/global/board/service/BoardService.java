package com.it.Mujakjung_be.global.board.service;

import com.it.Mujakjung_be.global.board.dto.BoardDto;
import com.it.Mujakjung_be.global.board.entity.BoardEntity;
import com.it.Mujakjung_be.global.board.repository.BoardRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.it.Mujakjung_be.global.member.entity.MemberEntity;
import com.it.Mujakjung_be.global.member.repository.MemberRepository;
import org.springframework.security.access.AccessDeniedException;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BoardService {
    private final BoardRepository repository; // 주입!
    private final MemberRepository memberRepository;

    public BoardDto write(BoardDto dto , String email) throws IOException {
        MemberEntity member = memberRepository.findByEmail(email).orElseThrow(()-> new IllegalArgumentException("회원을 찾을 수 없습니다"));
        String fileName  = null ;
        String filePath = null;

        if(dto.getFile() != null && !dto.getFile().isEmpty()){
            String uploadDir = "C:/uploads/";
            File uploadFolder = new File(uploadDir);
            if(!uploadFolder.exists()) uploadFolder.mkdirs();

            fileName = UUID.randomUUID().toString() + "_" + dto.getFile().getOriginalFilename();
            filePath = uploadDir  + fileName;
            dto.getFile().transferTo(new File(filePath));
        }
        BoardEntity board = BoardEntity.builder()
                .title(dto.getTitle())
                .writer(member.getNickname())
                .memberId(member.getId())
                .content(dto.getContent())
                .fileName(fileName).filePath(filePath)
                .build();

        // 수정 전: return new BoardDto(repository.save(board));
        // 수정 후:
        BoardEntity savedBoard = repository.save(board);
        return BoardDto.fromEntity(savedBoard); // 여기서 BoardDto 내부에 만든 static 메서드를 호출!
    }

    public List<BoardDto> findAll() {
        return repository.findAll().stream()
                .map(BoardDto::fromEntity) // 👈 이렇게 수정하세요!
                .collect(Collectors.toList());
    }
    @Transactional
    public void delete(Long id , String email){
        // 로그인 회원 조회
        MemberEntity member = memberRepository.findByEmail(email).orElseThrow(()-> new IllegalArgumentException("회원을 찾을 수 없습니다"));
        // 게시글 조회
        BoardEntity board = repository.findById(id).orElseThrow(()-> new IllegalArgumentException("게시글을 찾을 수 없습니다"));
        // 작성자 권한 확인
        if(board.getMemberId() == null  ||!board.getMemberId().equals(member.getId())){
            throw new AccessDeniedException("본인 게시글만 삭제 할 수 있습니다");
        }
        //게시글  삭제
        repository.delete(board);
    }

    public BoardDto findById(Long id) {
        BoardEntity board = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("게시글 없음"));

        return BoardDto.builder().id(board.getId()).title(board.getTitle()).writer(board.getWriter()).content(board.getContent()).build();
    }

    @Transactional // 데이터 변경이 일어날 때는 꼭 붙여줘!
    public Long update(Long id, BoardDto dto, String email) {
        // 로그인 회원 조회
        MemberEntity member = memberRepository.findByEmail(email ).orElseThrow(()-> new IllegalArgumentException("회원을 찾을 수 없습니다"));
        // 게시글 조회
        BoardEntity board = repository.findById(id).orElseThrow(() -> new IllegalArgumentException("게시글을 찾을 수 없습니다"));

        // 작성자 권환 확인
        if(board.getMemberId()== null || !board.getMemberId().equals(member.getId())){
            throw new AccessDeniedException("본인 게시글만 수정할 수 있습니다");
        }
        // 게시글 수정
        board.update(dto.getTitle(), dto.getContent());
        return id;
    }
}
