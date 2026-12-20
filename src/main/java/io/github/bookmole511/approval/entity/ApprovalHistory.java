package io.github.bookmole511.approval.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApprovalHistory {
    private String id;
    private String approvalId;
    private String actorId;
    private String action;
    private String comment;
    private LocalDateTime createdAt;
}
