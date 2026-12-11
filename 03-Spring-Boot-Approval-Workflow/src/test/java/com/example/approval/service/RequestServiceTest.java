package com.example.approval.service;

import com.example.approval.dto.request.CreateRequestDto;
import com.example.approval.dto.request.RequestDecisionDto;
import com.example.approval.dto.request.RequestResponseDto;
import com.example.approval.exception.BadRequestException;
import com.example.approval.exception.ForbiddenException;
import com.example.approval.model.ApprovalRequest;
import com.example.approval.model.User;
import com.example.approval.model.enums.RequestCategory;
import com.example.approval.model.enums.RequestPriority;
import com.example.approval.model.enums.RequestStatus;
import com.example.approval.model.enums.Role;
import com.example.approval.repository.RequestRepository;
import com.example.approval.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RequestServiceTest {

    @Mock
    private RequestRepository requestRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RequestNumberService requestNumberService;

    @InjectMocks
    private RequestService requestService;

    @Test
    void fullWorkflowLifecycleSucceeds() {
        User admin = user("6744b0a1f1a2b3c4d5e6f001", "Priya Sharma", Role.ADMIN, true);
        User reviewer = user("6744b0a1f1a2b3c4d5e6f002", "Ravi Kumar", Role.REVIEWER, true);
        User creator = user("6744b0a1f1a2b3c4d5e6f004", "Asha Nair", Role.USER, true);

        when(userRepository.findById(creator.getId())).thenReturn(Optional.of(creator));
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(userRepository.findById(reviewer.getId())).thenReturn(Optional.of(reviewer));
        when(requestNumberService.next()).thenReturn("REQ-2026-ABCDEF12");

        final ApprovalRequest[] stored = new ApprovalRequest[1];
        when(requestRepository.save(any(ApprovalRequest.class))).thenAnswer(inv -> {
            ApprovalRequest req = inv.getArgument(0);
            if (req.getId() == null) {
                req.setId("req-1");
            }
            stored[0] = req;
            return req;
        });
        when(requestRepository.findById("req-1")).thenAnswer(inv -> Optional.ofNullable(stored[0]));

        RequestResponseDto created = requestService.create(
                new CreateRequestDto("New laptop", "Laptop for new joiner", RequestCategory.IT, RequestPriority.HIGH),
                creator.getId());
        assertThat(created.status()).isEqualTo(RequestStatus.DRAFT);

        RequestResponseDto submitted = requestService.submit("req-1", creator.getId());
        assertThat(submitted.status()).isEqualTo(RequestStatus.PENDING);

        RequestResponseDto assigned = requestService.assign("req-1", reviewer.getId(), admin.getId());
        assertThat(assigned.assignedReviewer().name()).isEqualTo("Ravi Kumar");

        RequestResponseDto approved = requestService.decide(
                "req-1", new RequestDecisionDto("Budget available"), reviewer.getId(), true);
        assertThat(approved.status()).isEqualTo(RequestStatus.APPROVED);

        RequestResponseDto closed = requestService.close("req-1", admin.getId());
        assertThat(closed.status()).isEqualTo(RequestStatus.CLOSED);

        RequestResponseDto archived = requestService.archive("req-1", admin.getId());
        assertThat(archived.archived()).isTrue();
        assertThat(archived.history()).hasSize(6);
    }

    @Test
    void inactiveUserAndAssigningNonReviewerAreRejected() {
        User inactive = user("6744b0a1f1a2b3c4d5e6f007", "Suresh Babu", Role.USER, false);
        User admin = user("6744b0a1f1a2b3c4d5e6f001", "Priya Sharma", Role.ADMIN, true);
        User normalUser = user("6744b0a1f1a2b3c4d5e6f004", "Asha Nair", Role.USER, true);

        when(userRepository.findById(inactive.getId())).thenReturn(Optional.of(inactive));
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(userRepository.findById(normalUser.getId())).thenReturn(Optional.of(normalUser));

        assertThatThrownBy(() -> requestService.create(
                new CreateRequestDto("Title", "Desc", RequestCategory.IT, RequestPriority.LOW),
                inactive.getId()))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("User is inactive");

        assertThatThrownBy(() -> requestService.assign("req-1", normalUser.getId(), admin.getId()))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Assignee must have REVIEWER role");
    }

    private User user(String id, String name, Role role, boolean active) {
        User u = new User();
        u.setId(id);
        u.setName(name);
        u.setRole(role);
        u.setActive(active);
        return u;
    }
}
