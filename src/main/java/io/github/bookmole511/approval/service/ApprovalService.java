package io.github.bookmole511.approval.service;

import io.github.bookmole511.approval.dto.CreateApprovalRequest;
import io.github.bookmole511.approval.dto.UpdateStatusRequest;
import io.github.bookmole511.approval.entity.Approval;
import io.github.bookmole511.approval.entity.ApprovalHistory;
import io.github.bookmole511.approval.exception.ApprovalConflictException;
import io.github.bookmole511.approval.exception.ApprovalForbiddenException;
import io.github.bookmole511.approval.exception.ApprovalNotFoundException;
import io.github.bookmole511.approval.exception.ApprovalValidationException;
import io.github.bookmole511.approval.mapper.ApprovalMapper;
import io.github.bookmole511.approval.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ApprovalService {

    private final ApprovalMapper approvalMapper;
    private final UserMapper userMapper;

    @Transactional
    public Approval create(CreateApprovalRequest request, String requesterId) {
        List<String> approvers = request.getApprovers();
        if (approvers.contains(requesterId)) {
            throw new ApprovalValidationException("요청자는 결재선에 포함될 수 없습니다.");
        }
        if (new HashSet<>(approvers).size() != approvers.size()) {
            throw new ApprovalValidationException("결재선에 같은 승인자를 중복해서 넣을 수 없습니다.");
        }
        if (userMapper.countActiveByIds(approvers) != approvers.size()) {
            throw new ApprovalValidationException("결재선에 없는 사용자이거나 비활성 사용자가 있습니다.");
        }

        Approval approval = Approval.builder()
                .id(UUID.randomUUID().toString())
                .title(request.getTitle())
                .description(request.getDescription())
                .type(request.getType())
                .amount(request.getAmount())
                .status("pending")
                .requesterId(requesterId)
                .approvers(approvers)
                .currentApprover(approvers.get(0))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        approvalMapper.insert(approval);
        for (int i = 0; i < approvers.size(); i++) {
            approvalMapper.insertApprover(approval.getId(), i + 1, approvers.get(i));
        }
        recordHistory(approval.getId(), requesterId, "created", null, approval.getCreatedAt());
        return approval;
    }

    public List<Approval> findAll(String status, String type, String requesterId, String userId, int page, int limit) {
        validatePage(page, limit);
        int offset = (page - 1) * limit;
        return approvalMapper.findAll(status, type, requesterId, userId, offset, limit);
    }

    public int countAll(String status, String type, String requesterId, String userId) {
        return approvalMapper.countAll(status, type, requesterId, userId);
    }

    public Approval findVisible(String id, String userId) {
        Approval approval = approvalMapper.findById(id);
        if (approval == null) {
            throw new ApprovalNotFoundException();
        }
        if (!canView(approval, userId)) {
            throw new ApprovalForbiddenException("이 승인 요청을 볼 권한이 없습니다.");
        }
        return approval;
    }

    public List<ApprovalHistory> findHistory(String id, String userId) {
        findVisible(id, userId);
        return approvalMapper.findHistory(id);
    }

    @Transactional
    public Approval updateStatus(String id, UpdateStatusRequest request, String userId) {
        Approval approval = approvalMapper.findByIdForUpdate(id);
        if (approval == null) {
            throw new ApprovalNotFoundException();
        }
        if (!"pending".equals(approval.getStatus())) {
            throw new ApprovalConflictException("이미 처리된 요청입니다.");
        }
        if (userId.equals(approval.getRequesterId())) {
            throw new ApprovalForbiddenException("요청자는 자기 문서를 승인할 수 없습니다.");
        }
        if (!userId.equals(approval.getCurrentApprover())) {
            throw new ApprovalForbiddenException("현재 승인 권한이 없습니다.");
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

        if (approvalMapper.updateStatus(approval) == 0) {
            throw new ApprovalConflictException("이미 처리된 요청입니다.");
        }
        recordHistory(approval.getId(), userId, request.getStatus(), request.getComment(), approval.getUpdatedAt());
        return approval;
    }

    @Transactional
    public void cancel(String id, String userId) {
        Approval approval = approvalMapper.findByIdForUpdate(id);
        if (approval == null) {
            throw new ApprovalNotFoundException();
        }
        if (!userId.equals(approval.getRequesterId())) {
            throw new ApprovalForbiddenException("요청자만 취소할 수 있습니다.");
        }
        if (!"pending".equals(approval.getStatus())) {
            throw new ApprovalConflictException("진행 중인 요청만 취소할 수 있습니다.");
        }
        approval.setStatus("cancelled");
        approval.setUpdatedAt(LocalDateTime.now());
        if (approvalMapper.updateStatus(approval) == 0) {
            throw new ApprovalConflictException("진행 중인 요청만 취소할 수 있습니다.");
        }
        recordHistory(approval.getId(), userId, "cancelled", null, approval.getUpdatedAt());
    }

    private void recordHistory(String approvalId, String actorId, String action, String comment, LocalDateTime createdAt) {
        approvalMapper.insertHistory(ApprovalHistory.builder()
                .id(UUID.randomUUID().toString())
                .approvalId(approvalId)
                .actorId(actorId)
                .action(action)
                .comment(comment)
                .createdAt(createdAt)
                .build());
    }

    private void validatePage(int page, int limit) {
        if (page < 1 || limit < 1 || limit > 100) {
            throw new ApprovalValidationException("page는 1 이상, limit은 1 이상 100 이하여야 합니다.");
        }
    }

    private boolean canView(Approval approval, String userId) {
        if (userId.equals(approval.getRequesterId())) {
            return true;
        }
        return approval.getApprovers() != null && approval.getApprovers().contains(userId);
    }
}
