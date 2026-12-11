package com.example.approvalflow.controller;

import com.example.approvalflow.enums.RequestCategory;
import com.example.approvalflow.enums.RequestPriority;
import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.model.ApprovalRequest;
import com.example.approvalflow.service.RequestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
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
    void createRequestReturnsWrappedApiResponse() throws Exception {
        ApprovalRequest created = new ApprovalRequest();
        created.setId("req1");
        created.setRequestNo("REQ-2026-000001");
        created.setTitle("Monitor Purchase");
        created.setCategory(RequestCategory.IT);
        created.setPriority(RequestPriority.MEDIUM);
        created.setStatus(RequestStatus.DRAFT);

        when(requestService.createDraft(any())).thenReturn(created);

        mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Monitor Purchase",
                                  "description": "27-inch monitor",
                                  "category": "IT",
                                  "priority": "MEDIUM",
                                  "createdByUserId": "u1"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.requestNo").value("REQ-2026-000001"))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    @Test
    void listRequestsReturnsListInData() throws Exception {
        ApprovalRequest req = new ApprovalRequest();
        req.setId("req1");
        req.setStatus(RequestStatus.PENDING);

        when(requestService.listRequests(null, null, null)).thenReturn(List.of(req));

        mockMvc.perform(get("/api/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value("req1"));
    }
}
