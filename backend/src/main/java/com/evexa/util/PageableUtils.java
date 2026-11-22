package com.evexa.util;

import com.evexa.exception.BadRequestException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;
import java.util.TreeSet;

public final class PageableUtils {

    private PageableUtils() {
    }

    public static void requireSortableBy(Pageable pageable, Set<String> allowedProperties) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowedProperties.contains(order.getProperty())) {
                throw new BadRequestException("Sorting by '" + order.getProperty()
                        + "' is not allowed. Allowed: " + new TreeSet<>(allowedProperties));
            }
        }
    }
}