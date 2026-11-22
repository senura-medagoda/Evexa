package com.evexa.mapper;

import com.evexa.dto.response.TicketCategoryResponse;
import com.evexa.model.TicketCategory;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface TicketCategoryMapper {

    @Mapping(target = "sectionId", source = "section.id")
    @Mapping(target = "sectionName", source = "section.name")
    @Mapping(target = "capacity", source = "section.seatCount")
    TicketCategoryResponse toResponse(TicketCategory category);

    List<TicketCategoryResponse> toResponses(List<TicketCategory> categories);
}