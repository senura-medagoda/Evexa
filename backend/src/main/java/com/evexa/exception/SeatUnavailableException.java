package com.evexa.exception;

import java.util.List;

public class SeatUnavailableException extends RuntimeException {

    private final List<Long> seatIds;

    public SeatUnavailableException(List<Long> seatIds) {
        super("One or more of the selected seats are no longer available.");
        this.seatIds = List.copyOf(seatIds);
    }

    public List<Long> getSeatIds() {
        return seatIds;
    }
}