package com.evexa.repository;

import com.evexa.model.Booking;
import com.evexa.model.enums.BookingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @EntityGraph(attributePaths = {"event"})
    Optional<Booking> findByIdAndCustomerId(Long id, Long customerId);

    @EntityGraph(attributePaths = {"event"})
    Page<Booking> findByCustomerId(Long customerId, Pageable pageable);

    @EntityGraph(attributePaths = {"event"})
    Page<Booking> findByCustomerIdAndStatus(Long customerId, BookingStatus status, Pageable pageable);

    long countByCustomerIdAndStatus(Long customerId, BookingStatus status);

    boolean existsByEventId(Long eventId);

    boolean existsByEventIdAndStatusIn(Long eventId, Collection<BookingStatus> statuses);

    /** Locks the booking row, but only if it belongs to the customer. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id and b.customerId = :customerId")
    Optional<Booking> findOwnedForUpdate(@Param("id") Long id, @Param("customerId") Long customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> findByIdForUpdate(@Param("id") Long id);

    @Query("select b.id from Booking b where b.status = :status and b.expiresAt <= :now order by b.expiresAt")
    List<Long> findIdsExpiredBefore(@Param("status") BookingStatus status,
                                    @Param("now") Instant now,
                                    Pageable pageable);
    boolean existsByCustomerId(Long customerId);

    boolean existsByCustomerIdAndStatusIn(Long customerId, Collection<BookingStatus> statuses);

    @Query("select b.id from Booking b where b.event.id = :eventId and b.status in :statuses order by b.id")
    List<Long> findIdsByEventIdAndStatusIn(@Param("eventId") Long eventId,
                                           @Param("statuses") Collection<BookingStatus> statuses);
}