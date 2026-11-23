package com.evexa.dto.response;

import com.evexa.model.enums.SeatStatus;
import java.math.BigDecimal;

public record EventSeatResponse(
        Long id,
        String sectionName,
        String rowLabel,
        int seatNumber,
        String categoryName,
        BigDecimal price,
        SeatStatus status
) {
}