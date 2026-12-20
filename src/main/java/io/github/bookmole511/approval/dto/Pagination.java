package io.github.bookmole511.approval.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class Pagination {
    private int page;
    private int limit;
    private int total;
    private int totalPages;
}
