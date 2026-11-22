package com.evexa.util;

import com.evexa.exception.BadRequestException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PageableUtilsTest {

    private static final Set<String> ALLOWED = Set.of("title", "startTime");

    @Test
    @DisplayName("sorting by an allowed property passes")
    void allowedProperty_passes() {
        assertThatCode(() -> PageableUtils.requireSortableBy(PageRequest.of(0, 10, Sort.by("title")), ALLOWED))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("no sorting passes")
    void unsorted_passes() {
        assertThatCode(() -> PageableUtils.requireSortableBy(PageRequest.of(0, 10), ALLOWED))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("sorting by a property outside the whitelist is rejected")
    void unknownProperty_isRejected() {
        assertThatThrownBy(() -> PageableUtils.requireSortableBy(
                PageRequest.of(0, 10, Sort.by("organizer.passwordHash")), ALLOWED))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("organizer.passwordHash");
    }
}