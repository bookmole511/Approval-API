package com.example.approval.service;

import com.example.approval.dto.CreateApprovalRequest;
import com.example.approval.dto.UpdateStatusRequest;
import com.example.approval.entity.Approval;
import com.example.approval.mapper.ApprovalMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ApprovalService {

    private final ApprovalMapper approvalMapper;

    @Transactional
    public Approval create(CreateApprovalRequest request, String requesterId) {
        Approval approval = Approval.builder()
                .id(UUID.randomUUID().toString())
                .title(request.getTitle())
                .description(request.getDescription())
                .type(request.getType())
                .amount(request.getAmount())
                .status("pending")
                .requesterId(requesterId)
                .approvers(request.getApprovers())
                .currentApprover(request.getApprovers().get(0))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        approvalMapper.insert(approval);
        List<String> approvers = approval.getApprovers();
        for (int i = 0; i < approvers.size(); i++) {
            approvalMapper.insertApprover(approval.getId(), i + 1, approvers.get(i));
        }
        return approval;
    }

    public List<Approval> findAll(String status, String type, String requesterId, String userId, int page, int limit) {
        int offset = (page - 1) * limit;
        return approvalMapper.findAll(status, type, requesterId, userId, offset, limit);
    }

    public int countAll(String status, String type, String requesterId, String userId) {
        return approvalMapper.countAll(status, type, requesterId, userId);
    }

    public Approval findById(String id) {
        return approvalMapper.findById(id);
    }

    @Transactional
    public Approval updateStatus(String id, UpdateStatusRequest request, String userId) {
        Approval approval = approvalMapper.findById(id);
        if (approval == null) {
            throw new IllegalArgumentException("NOT_FOUND");
        }
        if (!"pending".equals(approval.getStatus())) {
            throw new IllegalStateException("CONFLICT");
        }
        if (!userId.equals(approval.getCurrentApprover())) {
            throw new SecurityException("FORBIDDEN");
        }

        approval.setStatus(request.getStatus());
        approval.setComment(request.getComment());
        approval.setUpdatedAt(LocalDateTime.now());

        if ("approved".equals(request.getStatus()) && approval.getApprovers() != null) {
            int idx = approval.getApprovers().indexOf(userId);
            if (idx >= 0 && idx < approval.getApprovers().size() - 1) {
                approval.setCurrentApprover(approval.getApprovers().get(idx + 1));
                approval.setStatus("pending");
            }
        }

        approvalMapper.updateStatus(approval);
        return approval;
    }

    @Transactional
    public void cancel(String id, String userId) {
        Approval approval = approvalMapper.findById(id);
        if (approval == null) {
            throw new IllegalArgumentException("NOT_FOUND");
        }
        if (!userId.equals(approval.getRequesterId())) {
            throw new SecurityException("FORBIDDEN");
        }
        if (!"pending".equals(approval.getStatus())) {
            throw new IllegalStateException("CONFLICT");
        }
        approval.setStatus("cancelled");
        approval.setUpdatedAt(LocalDateTime.now());
        approvalMapper.updateStatus(approval);
    }
}
