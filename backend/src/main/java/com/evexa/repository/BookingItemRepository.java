package com.evexa.repository;

import com.evexa.model.BookingItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BookingItemRepository extends JpaRepository<BookingItem, Long> {

    List<BookingItem> findByBookingIdOrderByIdAsc(Long bookingId);

    long countByBookingId(Long bookingId);
}