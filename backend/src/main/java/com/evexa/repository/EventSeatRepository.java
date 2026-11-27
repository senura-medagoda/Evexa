package com.evexa.repository;

import com.evexa.model.EventSeat;
import com.evexa.model.enums.SeatStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface EventSeatRepository extends JpaRepository<EventSeat, Long> {

    /**
     * Locks the requested seats ("SELECT ... FOR UPDATE"). Competing transactions wait here until
     * this one commits. Ordering by id means every transaction takes its locks in the same order,
     * which makes deadlocks impossible.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from EventSeat s where s.id in :seatIds and s.eventId = :eventId order by s.id")
    List<EventSeat> lockSeats(@Param("eventId") Long eventId, @Param("seatIds") Collection<Long> seatIds);

    List<EventSeat> findByEventIdOrderByVenueSeatIdAsc(Long eventId);

    long countByEventIdAndStatus(Long eventId, SeatStatus status);

    /** Copies every seat of the event's priced sections into event_seats, in one statement. */
    @Modifying
    @Query(value = """
            INSERT INTO event_seats
                (event_id, venue_seat_id, ticket_category_id, section_name, row_label, seat_number,
                 category_name, price, status, version, created_at, updated_at)
            SELECT tc.event_id, vs.id, tc.id, vsec.name, vs.row_label, vs.seat_number,
                   tc.name, tc.price, 'AVAILABLE', 0, :now, :now
            FROM ticket_categories tc
            JOIN venue_sections vsec ON vsec.id = tc.section_id
            JOIN venue_seats vs ON vs.section_id = vsec.id
            WHERE tc.event_id = :eventId
            ORDER BY vs.id
            """, nativeQuery = true)
    int generateForEvent(@Param("eventId") Long eventId, @Param("now") Instant now);

    /** Compare-and-set: only seats still held by this booking, and still within their hold, become SOLD. */
    @Modifying
    @Query(value = """
            UPDATE event_seats
            SET status = 'SOLD', held_until = NULL, version = version + 1, updated_at = :now
            WHERE booking_id = :bookingId AND status = 'HELD' AND held_until > :now
            """, nativeQuery = true)
    int markHeldSeatsSold(@Param("bookingId") Long bookingId, @Param("now") Instant now);

    /** Frees the seats still held by this booking. Seats that moved to a newer booking are untouched. */
    @Modifying
    @Query(value = """
            UPDATE event_seats
            SET status = 'AVAILABLE', held_until = NULL, booking_id = NULL, version = version + 1, updated_at = :now
            WHERE booking_id = :bookingId AND status = 'HELD'
            """, nativeQuery = true)
    int releaseHeldSeats(@Param("bookingId") Long bookingId, @Param("now") Instant now);

    @Modifying
    @Query("delete from EventSeat s where s.eventId = :eventId")
    int deleteAllForEvent(@Param("eventId") Long eventId);

    /** Gives a customer more time on the PayHere page: only HELD seats of this booking, only ever later. */
    @Modifying
    @Query(value = """
            UPDATE event_seats
            SET held_until = :until, version = version + 1, updated_at = :now
            WHERE booking_id = :bookingId AND status = 'HELD' AND held_until < :until
            """, nativeQuery = true)
    int extendHold(@Param("bookingId") Long bookingId, @Param("until") Instant until, @Param("now") Instant now);

    /** A cancelled paid booking gives its SOLD seats back. */
    @Modifying
    @Query(value = """
            UPDATE event_seats
            SET status = 'AVAILABLE', held_until = NULL, booking_id = NULL, version = version + 1, updated_at = :now
            WHERE booking_id = :bookingId AND status = 'SOLD'
            """, nativeQuery = true)
    int releaseSoldSeats(@Param("bookingId") Long bookingId, @Param("now") Instant now);
}