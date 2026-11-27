package com.evexa.repository;

import com.evexa.model.Venue;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VenueRepository extends JpaRepository<Venue, Long> {

    Page<Venue> findByOrganizerId(Long organizerId, Pageable pageable);

    /** Ownership is part of the query: a venue of another organizer is simply "not found". */
    Optional<Venue> findByIdAndOrganizerId(Long id, Long organizerId);

    boolean existsByOrganizerIdAndName(Long organizerId, String name);

    boolean existsByOrganizerIdAndNameAndIdNot(Long organizerId, String name, Long id);
    boolean existsByOrganizerId(Long organizerId);
}