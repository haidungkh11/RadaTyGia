package vn.radartygia.user.repository;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;
import vn.radartygia.user.dto.UserSearchCriteria;
import vn.radartygia.user.entity.User;

public final class UserSpecifications {

    private static final char ESCAPE = '\\';

    private UserSpecifications() {
    }

    /** Parameterized criteria query; LIKE wildcards in user input are escaped. */
    public static Specification<User> matching(UserSearchCriteria criteria) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (criteria.q() != null && !criteria.q().isBlank()) {
                String pattern = "%" + escapeLike(criteria.q().strip().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.or(
                        cb.like(root.get("username"), pattern, ESCAPE),
                        cb.like(root.get("email"), pattern, ESCAPE),
                        cb.like(cb.lower(root.get("fullName")), pattern, ESCAPE)));
            }
            if (criteria.role() != null) {
                predicates.add(cb.equal(root.get("role"), criteria.role()));
            }
            if (criteria.status() != null) {
                predicates.add(cb.equal(root.get("status"), criteria.status()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
