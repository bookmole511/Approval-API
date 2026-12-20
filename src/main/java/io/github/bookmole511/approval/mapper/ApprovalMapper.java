package io.github.bookmole511.approval.mapper;

import io.github.bookmole511.approval.entity.Approval;
import io.github.bookmole511.approval.entity.ApprovalHistory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ApprovalMapper {
    void insert(Approval approval);
    void insertApprover(@Param("approvalId") String approvalId,
                        @Param("stepOrder") int stepOrder,
                        @Param("approverId") String approverId);
    Approval findById(@Param("id") String id);
    Approval findByIdForUpdate(@Param("id") String id);
    List<Approval> findAll(@Param("status") String status,
                           @Param("type") String type,
                           @Param("requesterId") String requesterId,
                           @Param("userId") String userId,
                           @Param("offset") int offset,
                           @Param("limit") int limit);
    int countAll(@Param("status") String status,
                 @Param("type") String type,
                 @Param("requesterId") String requesterId,
                 @Param("userId") String userId);
    int updateStatus(Approval approval);
    void insertHistory(ApprovalHistory history);
    List<ApprovalHistory> findHistory(@Param("approvalId") String approvalId);
}
