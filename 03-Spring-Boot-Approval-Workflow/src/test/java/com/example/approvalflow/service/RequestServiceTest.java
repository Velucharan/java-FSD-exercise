package com.example.approvalflow.service;

import com.example.approvalflow.dto.CreateRequestDto;
import com.example.approvalflow.dto.DecisionDto;
import com.example.approvalflow.dto.SubmitRequestDto;
import com.example.approvalflow.enums.RequestCategory;
import com.example.approvalflow.enums.RequestPriority;
import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.enums.Role;
import com.example.approvalflow.exception.BadRequestException;
import com.example.approvalflow.model.ApprovalRequest;
import com.example.approvalflow.model.User;
import com.example.approvalflow.repository.RequestRepository;
import com.example.approvalflow.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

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
    void createSubmitApproveLifecycleWorks() {
        User creator = new User();
        creator.setId("u1");
        creator.setName("Asha Nair");
        creator.setRole(Role.USER);
        creator.setActive(true);

        User reviewer = new User();
        reviewer.setId("r1");
        reviewer.setName("Ravi Kumar");
        reviewer.setRole(Role.REVIEWER);
        reviewer.setActive(true);

        when(userRepository.findById("u1")).thenReturn(Optional.of(creator));
        when(userRepository.findById("r1")).thenReturn(Optional.of(reviewer));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(requestNumberService.nextRequestNo()).thenReturn("REQ-2026-000001");
        when(requestRepository.save(any(ApprovalRequest.class))).thenAnswer(inv -> {
            ApprovalRequest req = inv.getArgument(0);
            if (req.getId() == null) {
                req.setId("req1");
            }
            return req;
        });

        ApprovalRequest draft = requestService.createDraft(new CreateRequestDto(
                "Laptop Request",
                "Need MacBook for dev",
                RequestCategory.PROCUREMENT,
                RequestPriority.HIGH,
                "u1"
        ));
        assertThat(draft.getStatus()).isEqualTo(RequestStatus.DRAFT);
        assertThat(creator.getActiveRequestCount()).isEqualTo(1);

        when(requestRepository.findById("req1")).thenReturn(Optional.of(draft));

        ApprovalRequest submitted = requestService.submit("req1", new SubmitRequestDto("r1", "Please review"));
        assertThat(submitted.getStatus()).isEqualTo(RequestStatus.PENDING);
        assertThat(submitted.getSla()).isNotNull();
        assertThat(submitted.getAssignedReviewer().getName()).isEqualTo("Ravi Kumar");

        ApprovalRequest approved = requestService.approve("req1", new DecisionDto("r1", "Approved within budget"));
        assertThat(approved.getStatus()).isEqualTo(RequestStatus.APPROVED);
        assertThat(approved.getDecision().getOutcome()).isEqualTo("APPROVED");
        assertThat(approved.getHistory()).hasSize(3);
    }

    @Test
    void submitFailsWhenAssignedUserIsNotReviewerOrAdmin() {
        User regularUser = new User();
        regularUser.setId("u2");
        regularUser.setName("Regular User");
        regularUser.setRole(Role.USER);
        regularUser.setActive(true);

        ApprovalRequest draft = new ApprovalRequest();
        draft.setId("req2");
        draft.setStatus(RequestStatus.DRAFT);
        draft.setDeleted(false);

        when(requestRepository.findById("req2")).thenReturn(Optional.of(draft));
        when(userRepository.findById("u2")).thenReturn(Optional.of(regularUser));

        assertThatThrownBy(() -> requestService.submit("req2", new SubmitRequestDto("u2", "Trying non-reviewer")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("REVIEWER or ADMIN");
    }
}
