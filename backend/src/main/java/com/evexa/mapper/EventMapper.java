package com.evexa.mapper;

import com.evexa.dto.response.EventDetailResponse;
import com.evexa.dto.response.EventSummaryResponse;
import com.evexa.dto.response.TicketCategoryResponse;
import com.evexa.model.Event;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", uses = VenueMapper.class, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface EventMapper {

    @Mapping(target = "venueName", source = "venue.name")
    @Mapping(target = "city", source = "venue.city")
    EventSummaryResponse toSummary(Event event);

    @Mapping(target = "organizerName", source = "event.organizer.fullName")
    @Mapping(target = "categories", source = "categories")
    EventDetailResponse toDetail(Event event, List<TicketCategoryResponse> categories);
}