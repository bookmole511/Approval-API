package io.github.bookmole511.approval.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateStatusRequest {
    @NotBlank
    @Pattern(regexp = "approved|rejected")
    private String status;

    @Size(max = 1000)
    private String comment;
}
