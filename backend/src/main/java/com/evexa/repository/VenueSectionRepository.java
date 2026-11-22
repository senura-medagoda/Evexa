package com.evexa.repository;

import com.evexa.model.VenueSection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VenueSectionRepository extends JpaRepository<VenueSection, Long> {

    List<VenueSection> findByVenueIdOrderByIdAsc(Long venueId);

    Optional<VenueSection> findByIdAndVenueId(Long id, Long venueId);

    boolean existsByVenueIdAndName(Long venueId, String name);
}