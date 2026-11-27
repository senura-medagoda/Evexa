package com.evexa.repository;

import com.evexa.model.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    Optional<Ticket> findByCode(String code);

    List<Ticket> findByBookingIdOrderByIdAsc(Long bookingId);

    /** A customer's own ticket (ownership is part of the query, so another customer's id simply finds nothing). */
    @Query("select t from Ticket t where t.id = :id "
            + "and t.bookingId in (select b.id from Booking b where b.customerId = :customerId)")
    Optional<Ticket> findOwnedById(@Param("id") Long id, @Param("customerId") Long customerId);

    /**
     * The check-in. One statement decides the race: only an ACTIVE ticket becomes USED, so when
     * two scanners hit the same ticket exactly one gets "1 row updated". The persistence context is
     * cleared so the caller re-reads fresh data.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE tickets
            SET status = 'USED', used_at = :now, checked_in_by = :staffId, updated_at = :now
            WHERE id = :id AND status = 'ACTIVE'
            """, nativeQuery = true)
    int markUsed(@Param("id") Long id, @Param("staffId") Long staffId, @Param("now") Instant now);

    /** Returns how many tickets were cancelled; a USED ticket is left alone and shows up as a shortfall. */
    @Modifying
    @Query(value = """
            UPDATE tickets
            SET status = 'CANCELLED', updated_at = :now
            WHERE booking_id = :bookingId AND status = 'ACTIVE'
            """, nativeQuery = true)
    int cancelActiveForBooking(@Param("bookingId") Long bookingId, @Param("now") Instant now);

    /** A locking read always sees the latest committed row, even inside a REPEATABLE READ snapshot. */
    @Query(value = "SELECT t.status FROM tickets t WHERE t.id = :id FOR SHARE", nativeQuery = true)
    Optional<String> findStatusForShare(@Param("id") Long id);
}