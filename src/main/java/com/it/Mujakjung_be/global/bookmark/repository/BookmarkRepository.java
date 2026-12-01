package com.it.Mujakjung_be.global.bookmark.repository;

import com.it.Mujakjung_be.global.bookmark.entity.BookmarkEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BookmarkRepository extends JpaRepository<BookmarkEntity , Long> {
    // 회원별 북마크 조회 (기존)
    List<BookmarkEntity> findByMemberId(Long memberId);
    // 회원 탈퇴 시 북마크 삭제 (신규)
    void deleteByMemberId(Long memberId);
}
