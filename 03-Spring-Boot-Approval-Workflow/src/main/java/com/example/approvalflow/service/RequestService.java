package com.example.approvalflow.service;

import com.example.approvalflow.dto.ActionRemarksDto;
import com.example.approvalflow.dto.CreateRequestDto;
import com.example.approvalflow.dto.DecisionDto;
import com.example.approvalflow.dto.SubmitRequestDto;
import com.example.approvalflow.enums.RequestPriority;
import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.enums.Role;
import com.example.approvalflow.exception.BadRequestException;
import com.example.approvalflow.exception.ResourceNotFoundException;
import com.example.approvalflow.model.ApprovalRequest;
import com.example.approvalflow.model.ApprovalRequest.Decision;
import com.example.approvalflow.model.ApprovalRequest.DecisionActor;
import com.example.approvalflow.model.ApprovalRequest.HistoryEntry;
import com.example.approvalflow.model.ApprovalRequest.SlaInfo;
import com.example.approvalflow.model.ApprovalRequest.UserSnapshot;
import com.example.approvalflow.model.User;
import com.example.approvalflow.repository.RequestRepository;
import com.example.approvalflow.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class RequestService {

    private final RequestRepository requestRepository;
    private final UserRepository userRepository;
    private final RequestNumberService requestNumberService;

    public RequestService(RequestRepository requestRepository,
                          UserRepository userRepository,
                          RequestNumberService requestNumberService) {
        this.requestRepository = requestRepository;
        this.userRepository = userRepository;
        this.requestNumberService = requestNumberService;
    }

    public ApprovalRequest createDraft(CreateRequestDto dto) {
        User creator = findActiveUser(dto.createdByUserId(), "Creator");
        Instant now = Instant.now();

        ApprovalRequest req = new ApprovalRequest();
        req.setRequestNo(requestNumberService.nextRequestNo());
        req.setTitle(dto.title().trim());
        req.setDescription(dto.description().trim());
        req.setCategory(dto.category());
        req.setPriority(dto.priority());
        req.setStatus(RequestStatus.DRAFT);
        req.setCreatedBy(new UserSnapshot(creator.getId(), creator.getName()));
        req.setArchived(false);
        req.setDeleted(false);
        req.setCreatedAt(now);
        req.setUpdatedAt(now);
        req.setVersion(1);
        req.getHistory().add(new HistoryEntry(
                "CREATED",
                null,
                RequestStatus.DRAFT.name(),
                creator.getName(),
                "Draft request created",
                now
        ));

        creator.setActiveRequestCount(creator.getActiveRequestCount() + 1);
        creator.setUpdatedAt(now);
        userRepository.save(creator);

        return requestRepository.save(req);
    }

    public List<ApprovalRequest> listRequests(RequestStatus status, RequestPriority priority, String reviewerId) {
        if (reviewerId != null && !reviewerId.isBlank()) {
            RequestStatus targetStatus = status != null ? status : RequestStatus.PENDING;
            return requestRepository.findByAssignedReviewerUserIdAndStatusAndDeletedFalse(reviewerId, targetStatus);
        }
        if (status != null) {
            return requestRepository.findByStatusAndDeletedFalse(status);
        }
        if (priority != null) {
            return requestRepository.findByPriority(priority).stream()
                    .filter(r -> !r.isDeleted())
                    .toList();
        }
        return requestRepository.findByDeletedFalse();
    }

    public ApprovalRequest getById(String id) {
        ApprovalRequest req = findExistingRequest(id);
        if (req.isDeleted()) {
            throw new ResourceNotFoundException("Request has been deleted: " + id);
        }
        return req;
    }

    public List<ApprovalRequest> getByUser(String userId) {
        return requestRepository.findByCreatedByUserIdAndDeletedFalse(userId);
    }

    public ApprovalRequest submit(String id, SubmitRequestDto dto) {
        ApprovalRequest req = getById(id);
        if (req.getStatus() != RequestStatus.DRAFT) {
            throw new BadRequestException("Only DRAFT requests can be submitted. Current status: " + req.getStatus());
        }

        User reviewer = findActiveUser(dto.reviewerId(), "Reviewer");
        if (reviewer.getRole() != Role.REVIEWER && reviewer.getRole() != Role.ADMIN) {
            throw new BadRequestException("Assigned user must have REVIEWER or ADMIN role");
        }

        Instant now = Instant.now();
        req.setAssignedReviewer(new UserSnapshot(reviewer.getId(), reviewer.getName()));
        req.setSubmittedAt(now);
        req.setSla(new SlaInfo(now.plus(slaDurationFor(req.getPriority())), false, null));
        req.setStatus(RequestStatus.PENDING);
        req.setUpdatedAt(now);
        req.setVersion(req.getVersion() + 1);
        req.getHistory().add(new HistoryEntry(
                "SUBMITTED",
                RequestStatus.DRAFT.name(),
                RequestStatus.PENDING.name(),
                req.getCreatedBy().getName(),
                dto.remarks() != null && !dto.remarks().isBlank() ? dto.remarks() : "Submitted for review",
                now
        ));

        return requestRepository.save(req);
    }

    public ApprovalRequest approve(String id, DecisionDto dto) {
        return applyDecision(id, dto, RequestStatus.APPROVED, "APPROVED");
    }

    public ApprovalRequest reject(String id, DecisionDto dto) {
        return applyDecision(id, dto, RequestStatus.REJECTED, "REJECTED");
    }

    public ApprovalRequest escalate(String id, ActionRemarksDto dto) {
        ApprovalRequest req = getById(id);
        if (req.getStatus() != RequestStatus.PENDING) {
            throw new BadRequestException("Only PENDING requests can be escalated. Current status: " + req.getStatus());
        }
        User actor = findActiveUser(dto.actorUserId(), "Actor");
        Instant now = Instant.now();

        req.setStatus(RequestStatus.ESCALATED);
        req.setEscalatedAt(now);
        if (req.getSla() != null) {
            req.getSla().setBreached(true);
            req.getSla().setBreachedAt(now);
        }
        req.setUpdatedAt(now);
        req.setVersion(req.getVersion() + 1);
        req.getHistory().add(new HistoryEntry(
                "ESCALATED",
                RequestStatus.PENDING.name(),
                RequestStatus.ESCALATED.name(),
                actor.getName(),
                dto.remarks() != null && !dto.remarks().isBlank() ? dto.remarks() : "Escalated due to SLA / priority",
                now
        ));

        return requestRepository.save(req);
    }

    public ApprovalRequest close(String id, ActionRemarksDto dto) {
        ApprovalRequest req = getById(id);
        if (req.getStatus() != RequestStatus.APPROVED && req.getStatus() != RequestStatus.REJECTED) {
            throw new BadRequestException("Only APPROVED or REJECTED requests can be closed");
        }
        User actor = findActiveUser(dto.actorUserId(), "Actor");
        Instant now = Instant.now();
        RequestStatus previous = req.getStatus();

        req.setStatus(RequestStatus.CLOSED);
        req.setClosedAt(now);
        req.setUpdatedAt(now);
        req.setVersion(req.getVersion() + 1);
        req.getHistory().add(new HistoryEntry(
                "CLOSED",
                previous.name(),
                RequestStatus.CLOSED.name(),
                actor.getName(),
                dto.remarks() != null && !dto.remarks().isBlank() ? dto.remarks() : "Request closed",
                now
        ));

        decrementCreatorActiveCount(req, now);
        return requestRepository.save(req);
    }

    public ApprovalRequest archive(String id, ActionRemarksDto dto) {
        ApprovalRequest req = getById(id);
        if (req.getStatus() != RequestStatus.CLOSED) {
            throw new BadRequestException("Only CLOSED requests can be archived");
        }
        User actor = findActiveUser(dto.actorUserId(), "Actor");
        Instant now = Instant.now();

        req.setArchived(true);
        req.setArchivedAt(now);
        req.setUpdatedAt(now);
        req.setVersion(req.getVersion() + 1);
        req.getHistory().add(new HistoryEntry(
                "ARCHIVED",
                req.getStatus().name(),
                req.getStatus().name(),
                actor.getName(),
                dto.remarks() != null && !dto.remarks().isBlank() ? dto.remarks() : "Request archived",
                now
        ));

        return requestRepository.save(req);
    }

    public void softDelete(String id, String actorUserId) {
        ApprovalRequest req = getById(id);
        String actorName = actorUserId != null && !actorUserId.isBlank()
                ? findActiveUser(actorUserId, "Actor").getName()
                : "SYSTEM";
        Instant now = Instant.now();

        if (req.getStatus() != RequestStatus.CLOSED) {
            decrementCreatorActiveCount(req, now);
        }

        req.setDeleted(true);
        req.setDeletedAt(now);
        req.setUpdatedAt(now);
        req.setVersion(req.getVersion() + 1);
        req.getHistory().add(new HistoryEntry(
                "SOFT_DELETED",
                req.getStatus().name(),
                req.getStatus().name(),
                actorName,
                "Request soft-deleted",
                now
        ));

        requestRepository.save(req);
    }

    private ApprovalRequest applyDecision(String id, DecisionDto dto, RequestStatus targetStatus, String action) {
        ApprovalRequest req = getById(id);
        if (req.getStatus() != RequestStatus.PENDING && req.getStatus() != RequestStatus.ESCALATED) {
            throw new BadRequestException("Only PENDING or ESCALATED requests can be " + action.toLowerCase());
        }

        User actor = findActiveUser(dto.actorUserId(), "Reviewer");
        if (actor.getRole() != Role.REVIEWER && actor.getRole() != Role.ADMIN) {
            throw new BadRequestException("Only REVIEWER or ADMIN can " + action.toLowerCase() + " a request");
        }

        Instant now = Instant.now();
        RequestStatus previousStatus = req.getStatus();
        req.setStatus(targetStatus);
        req.setDecision(new Decision(
                action,
                new DecisionActor(actor.getId(), actor.getName(), actor.getRole().name()),
                dto.reason().trim(),
                now
        ));
        req.setUpdatedAt(now);
        req.setVersion(req.getVersion() + 1);
        req.getHistory().add(new HistoryEntry(
                action,
                previousStatus.name(),
                targetStatus.name(),
                actor.getName(),
                dto.reason().trim(),
                now
        ));

        return requestRepository.save(req);
    }

    private ApprovalRequest findExistingRequest(String id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Approval request not found with id: " + id));
    }

    private User findActiveUser(String userId, String label) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(label + " not found with id: " + userId));
        if (!user.isActive()) {
            throw new BadRequestException(label + " is inactive: " + user.getName());
        }
        return user;
    }

    private void decrementCreatorActiveCount(ApprovalRequest req, Instant now) {
        if (req.getCreatedBy() == null || req.getCreatedBy().getUserId() == null) {
            return;
        }
        userRepository.findById(req.getCreatedBy().getUserId()).ifPresent(creator -> {
            if (creator.getActiveRequestCount() > 0) {
                creator.setActiveRequestCount(creator.getActiveRequestCount() - 1);
                creator.setUpdatedAt(now);
                userRepository.save(creator);
            }
        });
    }

    private Duration slaDurationFor(RequestPriority priority) {
        return switch (priority) {
            case CRITICAL -> Duration.ofHours(4);
            case HIGH -> Duration.ofHours(24);
            case MEDIUM -> Duration.ofHours(48);
            case LOW -> Duration.ofHours(72);
        };
    }
}
