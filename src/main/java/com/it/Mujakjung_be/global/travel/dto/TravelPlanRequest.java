package com.it.Mujakjung_be.global.travel.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TravelPlanRequest {

    private String title;
    private String summary;
    private String itinerary;
    // 여행 교통수단
    private String transport;

    // 여행 출발지 정보(JSON)
    private String departure;
}
