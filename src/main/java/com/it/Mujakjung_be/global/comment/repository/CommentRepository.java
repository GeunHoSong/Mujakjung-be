package com.it.Mujakjung_be.global.comment.repository;

import com.it.Mujakjung_be.global.comment.entity.CommentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

@Repository
public interface CommentRepository extends JpaRepository<CommentEntity, Long> {
    List<CommentEntity> findByBoardIdOrderByRegDateDesc(Long boardId);

    @Modifying
    @Query(value = "UPDATE comment SET user_id = NULL WHERE user_id = :memberId",
            nativeQuery = true)
    void anonymizeByMemberId(@Param("memberId") Long memberId);
}
