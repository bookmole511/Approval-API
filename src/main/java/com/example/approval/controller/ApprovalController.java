package com.example.approval.controller;

import com.example.approval.dto.ApiResponse;
import com.example.approval.dto.CreateApprovalRequest;
import com.example.approval.dto.UpdateStatusRequest;
import com.example.approval.entity.Approval;
import com.example.approval.service.ApprovalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/approvals")
@RequiredArgsConstructor
public class ApprovalController {

    private final ApprovalService approvalService;

    // 데모용: 실제로는 JWT Filter에서 추출
    private String getCurrentUserId(String authHeader) {
        return "demo-user-001";
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Approval>> create(
            @Valid @RequestBody CreateApprovalRequest request,
            @RequestHeader(value = "Authorization", required = false) String auth) {

        String userId = getCurrentUserId(auth);
        Approval created = approvalService.create(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, "승인 요청이 생성되었습니다."));
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String requesterId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int limit,
            @RequestHeader(value = "Authorization", required = false) String auth) {

        String userId = getCurrentUserId(auth);
        List<Approval> data = approvalService.findAll(status, type, requesterId, userId, page, limit);
        int total = approvalService.countAll(status, type, requesterId, userId);

        Map<String, Object> body = new HashMap<>();
        body.put("success", true);
        body.put("data", data);
        body.put("pagination", Map.of(
                "page", page,
                "limit", limit,
                "total", total,
                "totalPages", (int) Math.ceil((double) total / limit)
        ));
        return ResponseEntity.ok(body);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Approval>> getById(@PathVariable String id) {
        Approval approval = approvalService.findById(id);
        if (approval == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("NOT_FOUND", "승인 요청을 찾을 수 없습니다."));
        }
        return ResponseEntity.ok(ApiResponse.success(approval, null));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<Approval>> updateStatus(
            @PathVariable String id,
            @Valid @RequestBody UpdateStatusRequest request,
            @RequestHeader(value = "Authorization", required = false) String auth) {

        try {
            String userId = getCurrentUserId(auth);
            Approval updated = approvalService.updateStatus(id, request, userId);
            return ResponseEntity.ok(ApiResponse.success(updated, "승인 처리가 완료되었습니다."));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("NOT_FOUND", "승인 요청을 찾을 수 없습니다."));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("CONFLICT", "이미 처리된 요청입니다."));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("FORBIDDEN", "현재 승인 권한이 없습니다."));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> cancel(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String auth) {

        try {
            String userId = getCurrentUserId(auth);
            approvalService.cancel(id, userId);
            return ResponseEntity.ok(ApiResponse.success(null, "승인 요청이 취소되었습니다."));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("NOT_FOUND", "승인 요청을 찾을 수 없습니다."));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("FORBIDDEN", "요청자만 취소할 수 있습니다."));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("CONFLICT", "진행 중인 요청만 취소할 수 있습니다."));
        }
    }
}
