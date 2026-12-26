package com.it.Mujakjung_be.member;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.Mujakjung_be.global.member.dto.JoinRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MemberApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper om;

    private JoinRequest createRequest() {
        JoinRequest request = new JoinRequest();

        request.setEmail(UUID.randomUUID() + "@example.com");
        request.setPassword("test1234!");
        request.setConfirmPassword("test1234!");
        request.setName("테스트회원");
        request.setNickname("test" + UUID.randomUUID()
                .toString().substring(0, 8));

        return request;
    }

    private MockMultipartFile createMemberData(
            JoinRequest request) throws Exception {

        return new MockMultipartFile(
                "memberData",
                "member.json",
                "application/json",
                om.writeValueAsBytes(request)
        );
    }

    // 회원가입 성공 테스트
    @Test
    void joinTest() throws Exception {
        JoinRequest request = createRequest();

        mockMvc.perform(
                multipart("/api/member/join")
                        .file(createMemberData(request))
        )
                .andExpect(status().isOk())
                .andExpect(content().string("회원 가입 성공"));
    }

    // 중복 이메일 가입 테스트
    @Test
    void join_saves_member() throws Exception {
        JoinRequest request = createRequest();

        // 첫 번째 회원가입 성공
        mockMvc.perform(
                multipart("/api/member/join")
                        .file(createMemberData(request))
        )
                .andExpect(status().isOk());

        // 두 번째 회원가입 실패
        mockMvc.perform(
                multipart("/api/member/join")
                        .file(createMemberData(request))
        )
                .andExpect(status().isBadRequest())
                .andExpect(content().string("이미 가입된 이메일 입니다"));
    }
}