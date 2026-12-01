package com.it.Mujakjung_be.global.board.repository;

import com.it.Mujakjung_be.global.board.entity.BoardEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BoardRepository extends JpaRepository<BoardEntity, Long> {
    // 회원 탈퇴 시 게시글 작성자 익명화
    @Modifying
    @Query(value = "UPDATE board SET writer = '탈퇴 회원 ',member_id = NULL WHERE member_id = :memberId" , nativeQuery = true)
    void  anonymizeByMemberId(@Param("memberId") Long member_id);
}
