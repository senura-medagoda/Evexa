package com.evexa.mapper;

import com.evexa.dto.response.BookingItemResponse;
import com.evexa.dto.response.BookingResponse;
import com.evexa.dto.response.BookingSummaryResponse;
import com.evexa.model.Booking;
import com.evexa.model.BookingItem;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BookingMapper {

    @Mapping(target = "eventId", source = "booking.event.id")
    @Mapping(target = "eventTitle", source = "booking.event.title")
    @Mapping(target = "currency", constant = "LKR")
    @Mapping(target = "items", source = "items")
    BookingResponse toResponse(Booking booking, List<BookingItem> items);

    BookingItemResponse toItemResponse(BookingItem item);

    @Mapping(target = "eventId", source = "event.id")
    @Mapping(target = "eventTitle", source = "event.title")
    BookingSummaryResponse toSummary(Booking booking);
}