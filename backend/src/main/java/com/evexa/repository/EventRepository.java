package com.evexa.repository;

import com.evexa.model.Event;
import com.evexa.model.enums.EventStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long>, JpaSpecificationExecutor<Event> {

    /** Dynamic public search. The entity graph loads each event's venue in the same query (no N+1). */
    @Override
    @EntityGraph(attributePaths = {"venue"})
    Page<Event> findAll(Specification<Event> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"venue", "organizer"})
    Optional<Event> findByIdAndOrganizerId(Long id, Long organizerId);

    @EntityGraph(attributePaths = {"venue", "organizer"})
    Optional<Event> findByIdAndStatus(Long id, EventStatus status);

    @EntityGraph(attributePaths = {"venue"})
    Page<Event> findByOrganizerId(Long organizerId, Pageable pageable);

    @EntityGraph(attributePaths = {"venue"})
    Page<Event> findByOrganizerIdAndStatus(Long organizerId, EventStatus status, Pageable pageable);

    boolean existsByVenueId(Long venueId);
    boolean existsByIdAndStatus(Long id, EventStatus status);

    boolean existsByOrganizerId(Long organizerId);

    boolean existsByOrganizerIdAndStatus(Long organizerId, EventStatus status);
}