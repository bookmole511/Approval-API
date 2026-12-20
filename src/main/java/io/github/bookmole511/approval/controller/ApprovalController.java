package io.github.bookmole511.approval.controller;

import io.github.bookmole511.approval.auth.JwtAuthFilter;
import io.github.bookmole511.approval.dto.ApiResponse;
import io.github.bookmole511.approval.dto.CreateApprovalRequest;
import io.github.bookmole511.approval.dto.Pagination;
import io.github.bookmole511.approval.dto.UpdateStatusRequest;
import io.github.bookmole511.approval.entity.Approval;
import io.github.bookmole511.approval.entity.ApprovalHistory;
import io.github.bookmole511.approval.service.ApprovalService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/approvals")
@RequiredArgsConstructor
@Validated
public class ApprovalController {

    private final ApprovalService approvalService;

    @PostMapping
    public ResponseEntity<ApiResponse<Approval>> create(
            @Valid @RequestBody CreateApprovalRequest request,
            HttpServletRequest httpRequest) {

        Approval created = approvalService.create(request, currentUserId(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, "승인 요청이 생성되었습니다."));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<Approval>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String requesterId,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit,
            HttpServletRequest httpRequest) {

        String userId = currentUserId(httpRequest);
        List<Approval> data = approvalService.findAll(status, type, requesterId, userId, page, limit);
        int total = approvalService.countAll(status, type, requesterId, userId);
        Pagination pagination = Pagination.builder()
                .page(page)
                .limit(limit)
                .total(total)
                .totalPages((int) Math.ceil((double) total / limit))
                .build();
        return ResponseEntity.ok(ApiResponse.success(data, null, pagination));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Approval>> getById(
            @PathVariable String id,
            HttpServletRequest httpRequest) {
        Approval approval = approvalService.findVisible(id, currentUserId(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(approval, null));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<ApiResponse<List<ApprovalHistory>>> history(
            @PathVariable String id,
            HttpServletRequest httpRequest) {
        List<ApprovalHistory> history = approvalService.findHistory(id, currentUserId(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(history, null));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<Approval>> updateStatus(
            @PathVariable String id,
            @Valid @RequestBody UpdateStatusRequest request,
            HttpServletRequest httpRequest) {

        Approval updated = approvalService.updateStatus(id, request, currentUserId(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(updated, "승인 처리가 완료되었습니다."));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> cancel(
            @PathVariable String id,
            HttpServletRequest httpRequest) {

        approvalService.cancel(id, currentUserId(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(null, "승인 요청이 취소되었습니다."));
    }

    private String currentUserId(HttpServletRequest request) {
        return (String) request.getAttribute(JwtAuthFilter.USER_ID_ATTRIBUTE);
    }
}
