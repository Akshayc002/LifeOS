package com.lifeos.shared.web;

import java.util.List;
import org.springframework.data.domain.Page;

/**
 * Stable pagination envelope avoiding unstable PageImpl JSON serialization.
 */
public record PageDto<T>(
        List<T> content,
        int number,
        int size,
        long totalElements,
        int totalPages
) {
    public static <T> PageDto<T> from(Page<T> page) {
        return new PageDto<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }
}
