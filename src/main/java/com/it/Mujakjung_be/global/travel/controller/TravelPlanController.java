package com.it.Mujakjung_be.global.travel.controller;

import com.it.Mujakjung_be.global.member.entity.MemberEntity;
import com.it.Mujakjung_be.global.member.repository.MemberRepository;
import com.it.Mujakjung_be.global.travel.entity.TravelPlan;
import com.it.Mujakjung_be.global.travel.repository.TravelPlanRepository;
import com.it.Mujakjung_be.global.travel.service.TravelPlanService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import com.it.Mujakjung_be.global.travel.dto.TravelPlanRequest;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/mypage/travel-plans")
public class TravelPlanController {
    private final TravelPlanService service;
    private final TravelPlanRepository repository;
    private final MemberRepository mr;
    // 여행 일정 저장
    // 여행 일정 저장
    @PostMapping
    public ResponseEntity<?> saveTravelPlan(
            @RequestBody TravelPlanRequest request,
            Authentication au
    ) {
        // 로그인 회원 확인
        if (au == null || !au.isAuthenticated()) {
            return ResponseEntity.status(401)
                    .body("로그인이 필요합니다");
        }

        // 여행 제목 확인
        if (request.getTitle() == null
                || request.getTitle().isBlank()) {
            return ResponseEntity.badRequest()
                    .body("여행 제목을 입력하세요");
        }

        // 여행 상세 일정 확인
        if (request.getItinerary() == null
                || request.getItinerary().isBlank()) {
            return ResponseEntity.badRequest()
                    .body("여행 상세 일정이 없습니다");
        }

        // 여행 일정 저장
        TravelPlan saved = service.saveTravelPlan(
                request,
                au.getName()
        );

        // 저장 결과 반환
        return ResponseEntity.ok(Map.of(
                "message", "여행 일정 저장 성공",
                "id", saved.getId(),
                "title", saved.getTitle()
        ));
    }
    @GetMapping("/list")
    public ResponseEntity<?> getTravelList(Authentication au ){
        if(au == null || !au.isAuthenticated()){
            return ResponseEntity.status(401).body("로그인이 필요 합니다");

        }
        MemberEntity member  = mr.findByEmail(au.getName()).orElseThrow(()-> new RuntimeException("회원을 찾을 수 없습니다"));
        List<TravelPlan> travelPlans= service.getTravelList(au.getName());
        List<Map<String , Object>> result = travelPlans.stream().map(plan -> Map.<String , Object>of("id", plan.getId(), "title", plan.getTitle())).toList();
        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteTravelPlan (@PathVariable Long id , Authentication au){
        if(au == null || !au.isAuthenticated()){
            return ResponseEntity.status(401).body("로그인이 필요 합니다");
        }
        MemberEntity member = mr.findByEmail(au.getName()).orElseThrow(()-> new RuntimeException("여행지를 찾을 수 가 없습니다"));
        TravelPlan travelPlan = repository.findById(id).orElse(null);

        // 여행 일정 존재 여부 확인
        if (travelPlan == null) {
            return ResponseEntity.notFound().build();
        }

        // 본인의 여행 일정인지 확인
        if (!travelPlan.getMemberId().equals(member.getId())) {
            return ResponseEntity.status(403).body("수정 권한이 없습니다");
        }
        service.deleteTravelPlan(id , au.getName());
        return ResponseEntity.ok(Map.of("message", "여행 일정 삭제 완료"));
    }


    // 여행 상세 일정 조회
    @GetMapping("/{id}")
    public ResponseEntity<?> getTravelDetail(
            @PathVariable Long id,
            Authentication au
    ) {
        // 로그인 여부 확인
        if (au == null || !au.isAuthenticated()) {
            return ResponseEntity.status(401)
                    .body("로그인이 필요합니다");
        }

        // 로그인 회원 조회
        MemberEntity member = mr.findByEmail(au.getName())
                .orElseThrow(() ->
                        new RuntimeException("회원을 찾을 수 없습니다")
                );

        // 여행 일정 조회
        TravelPlan travelPlan = repository.findById(id)
                .orElse(null);

        // 여행 일정 존재 여부 확인
        if (travelPlan == null) {
            return ResponseEntity.notFound().build();
        }

        // 본인 여행 일정인지 확인
        if (!travelPlan.getMemberId().equals(member.getId())) {
            return ResponseEntity.status(403)
                    .body("조회 권한이 없습니다");
        }

        // 여행 상세 일정 반환
        return ResponseEntity.ok(Map.of(
                "id", travelPlan.getId(),
                "title", travelPlan.getTitle(),

                "summary", travelPlan.getSummary() == null
                        ? "" : travelPlan.getSummary(),

                "itinerary", travelPlan.getItinerary() == null
                        ? "[]" : travelPlan.getItinerary(),

                // 여행 교통수단 반환
                "transport", travelPlan.getTransport() == null
                        ? "" : travelPlan.getTransport(),

                // 여행 출발지 정보 반환
                "departure", travelPlan.getDeparture() == null
                        ? "{}" : travelPlan.getDeparture()
        ));
    }
}
