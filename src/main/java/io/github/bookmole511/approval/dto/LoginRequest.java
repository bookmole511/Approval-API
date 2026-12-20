package io.github.bookmole511.approval.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class LoginRequest {
    @NotBlank
    @Size(max = 50)
    private String loginId;

    @NotBlank
    @Size(max = 72)
    private String password;
}
