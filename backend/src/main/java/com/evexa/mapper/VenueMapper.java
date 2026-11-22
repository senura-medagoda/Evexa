package com.evexa.mapper;

import com.evexa.dto.response.SectionResponse;
import com.evexa.dto.response.VenueDetailResponse;
import com.evexa.dto.response.VenueSummaryResponse;
import com.evexa.model.Venue;
import com.evexa.model.VenueSection;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface VenueMapper {

    VenueSummaryResponse toSummary(Venue venue);

    SectionResponse toSectionResponse(VenueSection section);

    @Mapping(target = "sections", source = "sections")
    @Mapping(target = "capacity", source = "capacity")
    VenueDetailResponse toDetail(Venue venue, List<VenueSection> sections, int capacity);
}