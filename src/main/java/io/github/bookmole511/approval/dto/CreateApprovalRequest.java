package io.github.bookmole511.approval.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class CreateApprovalRequest {
    @NotBlank
    @Size(max = 200)
    private String title;

    @Size(max = 2000)
    private String description;

    @NotBlank
    @Size(max = 50)
    private String type;

    @PositiveOrZero
    private Long amount;

    @NotEmpty
    @Size(min = 1, max = 5)
    private List<@NotBlank @Size(max = 36) String> approvers;
}
