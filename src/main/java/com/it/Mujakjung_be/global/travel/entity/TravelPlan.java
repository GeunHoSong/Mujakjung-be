package com.it.Mujakjung_be.global.travel.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "travel_plan")
@Getter
@Setter
public class TravelPlan {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long memberId;
    private String title;

    // AI 여행 요약
    @Lob
    @Column(columnDefinition =  "TEXT")
    private String summary;

    //AI 여행 상세 일정(JSON)
    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String  itinerary;

    // 여행 교통 수단
    @Column(length = 30)
    private String transport;

    // 여행 출발지 정보(json)
    @Lob
    @Column(columnDefinition = "TEXT")
    private String departure;

}
