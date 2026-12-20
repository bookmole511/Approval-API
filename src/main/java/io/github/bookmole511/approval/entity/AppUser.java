package io.github.bookmole511.approval.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AppUser {
    private String id;
    private String loginId;
    private String passwordHash;
    private String name;
    private String status;
    private LocalDateTime createdAt;
}
