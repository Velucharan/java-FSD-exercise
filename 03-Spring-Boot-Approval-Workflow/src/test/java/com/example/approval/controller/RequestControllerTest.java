package com.example.approval.controller;

import com.example.approval.dto.common.PageResponseDto;
import com.example.approval.dto.request.RequestActorDto;
import com.example.approval.dto.request.RequestResponseDto;
import com.example.approval.model.enums.RequestCategory;
import com.example.approval.model.enums.RequestPriority;
import com.example.approval.model.enums.RequestStatus;
import com.example.approval.service.RequestService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RequestController.class)
class RequestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RequestService requestService;

    @Test
    void createRequestWithXUserIdHeaderReturnsCreatedEnvelope() throws Exception {
        RequestResponseDto created = new RequestResponseDto(
                "req-1", "REQ-2026-12345678", "New laptop", "Laptop for team",
                RequestCategory.IT, RequestPriority.HIGH, RequestStatus.DRAFT,
                new RequestActorDto("6744b0a1f1a2b3c4d5e6f004", "Asha Nair", null),
                null, null, null, null, null, null,
                false, null, false, null, List.of(), Instant.now(), Instant.now(), 1L);

        when(requestService.create(any(), eq("6744b0a1f1a2b3c4d5e6f004"))).thenReturn(created);

        mockMvc.perform(post("/api/requests")
                        .header("X-User-Id", "6744b0a1f1a2b3c4d5e6f004")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "New laptop",
                                  "description": "Laptop for team",
                                  "category": "IT",
                                  "priority": "HIGH"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.requestNo").value("REQ-2026-12345678"))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    @Test
    void missingXUserIdHeaderReturnsBadRequestApiError() throws Exception {
        mockMvc.perform(get("/api/requests"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Missing request header 'X-User-Id'"));
    }

    @Test
    void listRequestsReturnsPagedData() throws Exception {
        PageResponseDto<RequestResponseDto> page = new PageResponseDto<>(List.of(), 0, 20, 0, 0, true);
        when(requestService.search(any(), eq("6744b0a1f1a2b3c4d5e6f001"))).thenReturn(page);

        mockMvc.perform(get("/api/requests")
                        .header("X-User-Id", "6744b0a1f1a2b3c4d5e6f001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.page").value(0));
    }
}
