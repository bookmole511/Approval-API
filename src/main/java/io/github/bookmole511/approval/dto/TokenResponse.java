package io.github.bookmole511.approval.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class TokenResponse {
    private String tokenType;
    private String accessToken;
    private long expiresIn;
    private String refreshToken;
    private String userId;
}
