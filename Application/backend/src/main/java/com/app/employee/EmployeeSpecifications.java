package com.app.employee;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class EmployeeSpecifications {
    private static final char LIKE_ESCAPE = '!';

    private EmployeeSpecifications() {
    }

    public static Specification<Employee> matching(EmployeeFilter filter) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(criteriaBuilder.isNull(root.get("deletedAt")));
            if (filter.search() != null && !filter.search().isBlank()) {
                String pattern = "%" + escapeLike(filter.search().trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("name")), pattern, LIKE_ESCAPE),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("email")), pattern, LIKE_ESCAPE),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("department")), pattern, LIKE_ESCAPE)));
            }
            if (filter.department() != null && !filter.department().isBlank()) {
                predicates.add(criteriaBuilder.equal(
                        criteriaBuilder.lower(root.get("department")),
                        filter.department().trim().toLowerCase(Locale.ROOT)));
            }
            if (filter.status() != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), filter.status()));
            }
            if (filter.createdFrom() != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("createdAt"), filter.createdFrom()));
            }
            if (filter.createdBefore() != null) {
                predicates.add(criteriaBuilder.lessThan(root.get("createdAt"), filter.createdBefore()));
            }
            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }

    /** Makes %, _ and the escape character (!) match themselves, so a search for "50%" is literal. */
    static String escapeLike(String value) {
        StringBuilder escaped = new StringBuilder(value.length());
        for (char character : value.toCharArray()) {
            if (character == LIKE_ESCAPE || character == '%' || character == '_') escaped.append(LIKE_ESCAPE);
            escaped.append(character);
        }
        return escaped.toString();
    }
}
