package com.evexa.service;

import com.evexa.dto.request.AddSectionRequest;
import com.evexa.dto.request.VenueRequest;
import com.evexa.dto.response.PageResponse;
import com.evexa.dto.response.SectionResponse;
import com.evexa.dto.response.VenueDetailResponse;
import com.evexa.dto.response.VenueSummaryResponse;
import com.evexa.exception.BusinessRuleException;
import com.evexa.exception.DuplicateResourceException;
import com.evexa.exception.ResourceNotFoundException;
import com.evexa.mapper.VenueMapper;
import com.evexa.model.Venue;
import com.evexa.model.VenueSeat;
import com.evexa.model.VenueSection;
import com.evexa.repository.EventRepository;
import com.evexa.repository.UserRepository;
import com.evexa.repository.VenueRepository;
import com.evexa.repository.VenueSeatRepository;
import com.evexa.repository.VenueSectionRepository;
import com.evexa.util.PageableUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class VenueService {

    private static final Set<String> SORTABLE = Set.of("name", "city", "createdAt");

    private final VenueRepository venueRepository;
    private final VenueSectionRepository sectionRepository;
    private final VenueSeatRepository seatRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final VenueMapper venueMapper;

    @Transactional
    public VenueSummaryResponse create(Long organizerId, VenueRequest request) {
        String name = request.name().trim();
        if (venueRepository.existsByOrganizerIdAndName(organizerId, name)) {
            throw duplicateName(name);
        }
        Venue venue = Venue.builder()
                // getReferenceById builds a lightweight proxy: no SELECT needed, we only need the id for the FK.
                .organizer(userRepository.getReferenceById(organizerId))
                .name(name)
                .address(request.address().trim())
                .city(request.city().trim())
                .build();
        try {
            venueRepository.saveAndFlush(venue);
        } catch (DataIntegrityViolationException ex) {
            throw duplicateName(name);
        }
        return venueMapper.toSummary(venue);
    }

    @Transactional(readOnly = true)
    public PageResponse<VenueSummaryResponse> list(Long organizerId, Pageable pageable) {
        PageableUtils.requireSortableBy(pageable, SORTABLE);
        Page<Venue> page = venueRepository.findByOrganizerId(organizerId, pageable);
        return PageResponse.from(page.map(venueMapper::toSummary));
    }

    @Transactional(readOnly = true)
    public VenueDetailResponse get(Long organizerId, Long venueId) {
        Venue venue = findOwned(venueId, organizerId);
        List<VenueSection> sections = sectionRepository.findByVenueIdOrderByIdAsc(venueId);
        int capacity = sections.stream().mapToInt(VenueSection::getSeatCount).sum();
        return venueMapper.toDetail(venue, sections, capacity);
    }

    @Transactional
    public VenueSummaryResponse update(Long organizerId, Long venueId, VenueRequest request) {
        Venue venue = findOwned(venueId, organizerId);
        String name = request.name().trim();
        if (venueRepository.existsByOrganizerIdAndNameAndIdNot(organizerId, name, venueId)) {
            throw duplicateName(name);
        }
        // No save() needed: the entity is managed, so Hibernate detects the change and updates on commit.
        venue.setName(name);
        venue.setAddress(request.address().trim());
        venue.setCity(request.city().trim());
        return venueMapper.toSummary(venue);
    }

    @Transactional
    public SectionResponse addSection(Long organizerId, Long venueId, AddSectionRequest request) {
        Venue venue = findOwned(venueId, organizerId);
        String name = request.name().trim();
        if (sectionRepository.existsByVenueIdAndName(venueId, name)) {
            throw new DuplicateResourceException("This venue already has a section named '" + name + "'.");
        }
        VenueSection section = sectionRepository.save(VenueSection.builder()
                .venue(venue)
                .name(name)
                .rowCount(request.rows())
                .seatsPerRow(request.seatsPerRow())
                .build());
        seatRepository.saveAll(buildSeats(section));
        return venueMapper.toSectionResponse(section);
    }

    @Transactional
    public void delete(Long organizerId, Long venueId) {
        Venue venue = findOwned(venueId, organizerId);
        if (eventRepository.existsByVenueId(venueId)) {
            throw new BusinessRuleException("This venue is used by one or more events and cannot be deleted.");
        }
        // The database cascades the delete to the venue's sections and seats.
        venueRepository.delete(venue);
    }

    /** Generates the physical seats of a rectangular section: rows A, B, C... with seats 1..n. */
    static List<VenueSeat> buildSeats(VenueSection section) {
        List<VenueSeat> seats = new ArrayList<>(section.getSeatCount());
        for (int row = 0; row < section.getRowCount(); row++) {
            String rowLabel = String.valueOf((char) ('A' + row));
            for (int number = 1; number <= section.getSeatsPerRow(); number++) {
                seats.add(new VenueSeat(section, rowLabel, number));
            }
        }
        return seats;
    }

    private Venue findOwned(Long venueId, Long organizerId) {
        return venueRepository.findByIdAndOrganizerId(venueId, organizerId)
                .orElseThrow(() -> new ResourceNotFoundException("Venue not found with id " + venueId));
    }

    private static DuplicateResourceException duplicateName(String name) {
        return new DuplicateResourceException("You already have a venue named '" + name + "'.");
    }
}