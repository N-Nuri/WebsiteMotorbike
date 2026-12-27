package com.nguyen.motoparts.common.dto;

import org.springframework.data.domain.Page;

import java.util.List;

public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {
    /** Số trang từ địa chỉ URL: không âm, và đủ nhỏ để vị trí bắt đầu (trang x cỡ trang) không tràn số. */
    public static int safePage(int page) {
        return Math.min(Math.max(page, 0), 100_000);
    }

    public static <T> PageResponse<T> from(Page<T> p) {
        return new PageResponse<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
    }
}