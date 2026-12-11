package com.example.approvalflow.controller;

import com.example.approvalflow.common.ApiResponse;
import com.example.approvalflow.dto.ActionRemarksDto;
import com.example.approvalflow.dto.CreateRequestDto;
import com.example.approvalflow.dto.DecisionDto;
import com.example.approvalflow.dto.SubmitRequestDto;
import com.example.approvalflow.enums.RequestPriority;
import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.model.ApprovalRequest;
import com.example.approvalflow.service.RequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/requests")
@Tag(name = "Approval Requests", description = "Operations on the requests collection")
public class RequestController {

    private final RequestService requestService;

    public RequestController(RequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping
    @Operation(summary = "Create a new approval request in DRAFT status")
    public ResponseEntity<ApiResponse<ApprovalRequest>> createRequest(@Valid @RequestBody CreateRequestDto dto) {
        ApprovalRequest created = requestService.createDraft(dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Draft request created successfully", created));
    }

    @GetMapping
    @Operation(summary = "List non-deleted approval requests with optional status, priority, or reviewerId filter")
    public ResponseEntity<ApiResponse<List<ApprovalRequest>>> listRequests(
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(required = false) RequestPriority priority,
            @RequestParam(required = false) String reviewerId) {
        List<ApprovalRequest> list = requestService.listRequests(status, priority, reviewerId);
        return ResponseEntity.ok(ApiResponse.success("Requests fetched successfully", list));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a single non-deleted approval request by id")
    public ResponseEntity<ApiResponse<ApprovalRequest>> getRequest(@PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.success("Request fetched successfully", requestService.getById(id)));
    }

    @GetMapping("/by-user/{userId}")
    @Operation(summary = "Get non-deleted requests created by a specific user")
    public ResponseEntity<ApiResponse<List<ApprovalRequest>>> getRequestsByUser(@PathVariable String userId) {
        return ResponseEntity.ok(ApiResponse.success("User requests fetched successfully",
                requestService.getByUser(userId)));
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "Submit a DRAFT request to a reviewer (moves to PENDING and sets SLA)")
    public ResponseEntity<ApiResponse<ApprovalRequest>> submitRequest(
            @PathVariable String id,
            @Valid @RequestBody SubmitRequestDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request submitted for review",
                requestService.submit(id, dto)));
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve a PENDING or ESCALATED request")
    public ResponseEntity<ApiResponse<ApprovalRequest>> approveRequest(
            @PathVariable String id,
            @Valid @RequestBody DecisionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request approved", requestService.approve(id, dto)));
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject a PENDING or ESCALATED request")
    public ResponseEntity<ApiResponse<ApprovalRequest>> rejectRequest(
            @PathVariable String id,
            @Valid @RequestBody DecisionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request rejected", requestService.reject(id, dto)));
    }

    @PostMapping("/{id}/escalate")
    @Operation(summary = "Escalate a PENDING request and mark SLA breached")
    public ResponseEntity<ApiResponse<ApprovalRequest>> escalateRequest(
            @PathVariable String id,
            @Valid @RequestBody ActionRemarksDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request escalated", requestService.escalate(id, dto)));
    }

    @PostMapping("/{id}/close")
    @Operation(summary = "Close an APPROVED or REJECTED request")
    public ResponseEntity<ApiResponse<ApprovalRequest>> closeRequest(
            @PathVariable String id,
            @Valid @RequestBody ActionRemarksDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request closed", requestService.close(id, dto)));
    }

    @PostMapping("/{id}/archive")
    @Operation(summary = "Archive a CLOSED request")
    public ResponseEntity<ApiResponse<ApprovalRequest>> archiveRequest(
            @PathVariable String id,
            @Valid @RequestBody ActionRemarksDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request archived", requestService.archive(id, dto)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Soft delete an approval request (sets deleted=true)")
    public ResponseEntity<ApiResponse<Void>> softDeleteRequest(
            @PathVariable String id,
            @RequestParam(required = false) String actorUserId) {
        requestService.softDelete(id, actorUserId);
        return ResponseEntity.ok(ApiResponse.success("Request soft-deleted", null));
    }
}
