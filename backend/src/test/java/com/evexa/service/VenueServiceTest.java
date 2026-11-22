package com.evexa.service;

import com.evexa.model.VenueSeat;
import com.evexa.model.VenueSection;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class VenueServiceTest {

    private static VenueSection section(int rows, int seatsPerRow) {
        return VenueSection.builder().name("Front").rowCount(rows).seatsPerRow(seatsPerRow).build();
    }

    @Test
    @DisplayName("a 3 x 4 section generates 12 seats labelled A1..C4")
    void buildSeats_generatesRectangularGrid() {
        List<VenueSeat> seats = VenueService.buildSeats(section(3, 4));

        assertThat(seats).hasSize(12);
        assertThat(seats.getFirst().getRowLabel()).isEqualTo("A");
        assertThat(seats.getFirst().getSeatNumber()).isEqualTo(1);
        assertThat(seats.getLast().getRowLabel()).isEqualTo("C");
        assertThat(seats.getLast().getSeatNumber()).isEqualTo(4);
    }

    @Test
    @DisplayName("every generated seat position is unique")
    void buildSeats_positionsAreUnique() {
        List<VenueSeat> seats = VenueService.buildSeats(section(26, 50));

        long distinct = seats.stream().map(s -> s.getRowLabel() + s.getSeatNumber()).distinct().count();
        assertThat(seats).hasSize(1300);
        assertThat(distinct).isEqualTo(1300);
    }
}