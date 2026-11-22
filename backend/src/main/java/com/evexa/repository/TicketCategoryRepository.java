package com.evexa.repository;

import com.evexa.model.TicketCategory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TicketCategoryRepository extends JpaRepository<TicketCategory, Long> {

    @EntityGraph(attributePaths = {"section"})
    List<TicketCategory> findByEventIdOrderByPriceAsc(Long eventId);

    Optional<TicketCategory> findByIdAndEventId(Long id, Long eventId);

    boolean existsByEventIdAndName(Long eventId, String name);

    boolean existsByEventIdAndNameAndIdNot(Long eventId, String name, Long id);

    boolean existsByEventIdAndSectionId(Long eventId, Long sectionId);

    long countByEventId(Long eventId);
}