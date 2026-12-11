package com.example.approval.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.example.approval.dto.request.CreateRequestDto;
import com.example.approval.dto.request.RequestDecisionDto;
import com.example.approval.dto.request.RequestResponseDto;
import com.example.approval.dto.request.RequestSearchDto;
import com.example.approval.exception.BadRequestException;
import com.example.approval.exception.ForbiddenException;
import com.example.approval.model.ApprovalRequest;
import com.example.approval.model.User;
import com.example.approval.model.enums.DecisionOutcome;
import com.example.approval.model.enums.HistoryAction;
import com.example.approval.model.enums.RequestCategory;
import com.example.approval.model.enums.RequestPriority;
import com.example.approval.model.enums.RequestStatus;
import com.example.approval.model.enums.Role;
import com.example.approval.repository.RequestRepository;
import com.example.approval.repository.UserRepository;
import com.example.approval.security.UserPrincipal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RequestServiceTest {

    @Mock
    private RequestRepository requestRepository;
    @Mock
    private UserRepository userRepository;

    private RequestService requestService;
    private User creator;
    private User reviewer;
    private User admin;

    @BeforeEach
    void setUp() {
        requestService = new RequestService(requestRepository, userRepository, new RequestNumberService());

        creator = user("u1", "Asha Nair", "asha@approvalflow.test", Role.USER);
        reviewer = user("r1", "Ravi Kumar", "ravi.reviewer@approvalflow.test", Role.REVIEWER);
        admin = user("a1", "Priya Sharma", "admin@approvalflow.test", Role.ADMIN);
    }

    @Test
    void fullWorkflowCreateSubmitAssignApproveCloseArchive() {
        when(userRepository.findById("u1")).thenReturn(Optional.of(creator));
        when(userRepository.findById("a1")).thenReturn(Optional.of(admin));
        when(userRepository.findById("r1")).thenReturn(Optional.of(reviewer));
        when(requestRepository.save(any(ApprovalRequest.class))).thenAnswer(inv -> {
            ApprovalRequest req = inv.getArgument(0);
            if (req.getId() == null) {
                req.setId("req-1");
            }
            return req;
        });

        RequestResponseDto created = requestService.create(
                new CreateRequestDto("Laptop upgrade", "Need 32GB RAM laptop", RequestCategory.IT, RequestPriority.HIGH),
                new UserPrincipal(creator));
        assertEquals(RequestStatus.DRAFT, created.status());
        assertEquals(HistoryAction.CREATED, created.history().get(0).action());

        ApprovalRequest stored = toEntity(created);
        when(requestRepository.findById("req-1")).thenReturn(Optional.of(stored));

        RequestResponseDto submitted = requestService.submit("req-1", new UserPrincipal(creator));
        assertEquals(RequestStatus.PENDING, submitted.status());
        assertNotNull(submitted.sla());

        RequestResponseDto assigned = requestService.assign("req-1", "r1", new UserPrincipal(admin));
        assertEquals("r1", assigned.assignedReviewer().userId());

        RequestResponseDto approved = requestService.decide(
                "req-1", new RequestDecisionDto("Approved for Q4 budget"), new UserPrincipal(reviewer), true);
        assertEquals(RequestStatus.APPROVED, approved.status());
        assertEquals(DecisionOutcome.APPROVED, approved.decision().outcome());

        RequestResponseDto closed = requestService.close("req-1", new UserPrincipal(admin));
        assertEquals(RequestStatus.CLOSED, closed.status());

        RequestResponseDto archived = requestService.archive("req-1", new UserPrincipal(admin));
        assertTrue(archived.archived());
    }

    @Test
    void escalateFailsBeforeSlaDeadlineAndSucceedsAfter() {
        when(userRepository.findById("r1")).thenReturn(Optional.of(reviewer));
        ApprovalRequest r = new ApprovalRequest();
        r.setId("req-sla");
        r.setStatus(RequestStatus.PENDING);
        r.setSla(new ApprovalRequest.SlaInfo(Instant.now().plus(2, ChronoUnit.DAYS), false, null));
        when(requestRepository.findById("req-sla")).thenReturn(Optional.of(r));

        assertThrows(BadRequestException.class,
                () -> requestService.escalate("req-sla", new UserPrincipal(reviewer)));

        r.getSla().setDueAt(Instant.now().minus(1, ChronoUnit.HOURS));
        when(requestRepository.save(any(ApprovalRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        RequestResponseDto escalated = requestService.escalate("req-sla", new UserPrincipal(reviewer));
        assertEquals(RequestStatus.ESCALATED, escalated.status());
        assertTrue(escalated.sla().breached());
    }

    @Test
    void userCanOnlySeeOwnRequestsInSearch() {
        when(userRepository.findById("u1")).thenReturn(Optional.of(creator));

        ApprovalRequest own = new ApprovalRequest();
        own.setId("req-own");
        own.setCreatedBy(new ApprovalRequest.UserSnapshot("u1", "Asha Nair"));
        own.setCreatedAt(Instant.now());

        ApprovalRequest other = new ApprovalRequest();
        other.setId("req-other");
        other.setCreatedBy(new ApprovalRequest.UserSnapshot("u2", "Karthik Raj"));
        other.setCreatedAt(Instant.now());

        when(requestRepository.findAll()).thenReturn(List.of(own, other));

        var result = requestService.search(new RequestSearchDto(null, null, null, null, null, 0, 20),
                new UserPrincipal(creator));
        assertEquals(1, result.totalElements());
        assertEquals("req-own", result.content().get(0).id());

        assertThrows(ForbiddenException.class,
                () -> requestService.byUser("u2", new UserPrincipal(creator), 0, 20));
    }

    private User user(String id, String name, String email, Role role) {
        User u = new User();
        u.setId(id);
        u.setName(name);
        u.setEmail(email);
        u.setRole(role);
        u.setActive(true);
        return u;
    }

    private ApprovalRequest toEntity(RequestResponseDto dto) {
        ApprovalRequest r = new ApprovalRequest();
        r.setId(dto.id());
        r.setRequestNo(dto.requestNo());
        r.setTitle(dto.title());
        r.setDescription(dto.description());
        r.setCategory(dto.category());
        r.setPriority(dto.priority());
        r.setStatus(dto.status());
        r.setCreatedBy(new ApprovalRequest.UserSnapshot(dto.createdBy().userId(), dto.createdBy().name()));
        return r;
    }
}
