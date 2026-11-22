package com.evexa.dto.response;

import java.math.BigDecimal;

public record TicketCategoryResponse(
        Long id,
        String name,
        BigDecimal price,
        Long sectionId,
        String sectionName,
        int capacity
) {
}