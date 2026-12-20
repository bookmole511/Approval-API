package io.github.bookmole511.approval.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Approval {
    private String id;
    private String title;
    private String description;
    private String type;
    private Long amount;
    private String status;
    private String requesterId;
    private List<String> approvers;
    private String currentApprover;
    private String comment;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
