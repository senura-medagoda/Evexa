package com.evexa.repository;

import com.evexa.model.Event;
import com.evexa.model.enums.EventCategory;
import com.evexa.model.enums.EventStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.Locale;

public final class EventSpecifications {

    /** Escape character for LIKE patterns. We avoid the backslash because MySQL also treats it as a string escape. */
    private static final char ESCAPE = '!';

    private EventSpecifications() {
    }

    public static Specification<Event> publishedAndUpcoming(Instant now) {
        return (root, query, cb) -> cb.and(
                cb.equal(root.get("status"), EventStatus.PUBLISHED),
                cb.greaterThan(root.<Instant>get("startTime"), now));
    }

    public static Specification<Event> titleContains(String text) {
        String pattern = "%" + escapeLike(text.trim().toLowerCase(Locale.ROOT)) + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.<String>get("title")), pattern, ESCAPE);
    }

    public static Specification<Event> hasCategory(EventCategory category) {
        return (root, query, cb) -> cb.equal(root.get("category"), category);
    }

    /** Case-insensitive because the column collation (utf8mb4_0900_ai_ci) is. */
    public static Specification<Event> inCity(String city) {
        return (root, query, cb) -> cb.equal(root.get("venue").<String>get("city"), city.trim());
    }

    public static Specification<Event> startsAtOrAfter(Instant from) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.<Instant>get("startTime"), from);
    }

    public static Specification<Event> startsAtOrBefore(Instant to) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.<Instant>get("startTime"), to);
    }

    /** Makes %, _ and the escape character literal, so a user typing "%" cannot match everything. */
    private static String escapeLike(String text) {
        return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}