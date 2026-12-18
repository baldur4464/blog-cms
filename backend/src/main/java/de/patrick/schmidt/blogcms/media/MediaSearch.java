package de.patrick.schmidt.blogcms.media;

import de.patrick.schmidt.blogcms.common.exception.BusinessException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Such-, Filter- und Sortierparameter der Mediathek (ADR-021 Kapitel 5).
 *
 * @param q     Freitext über Titel, Originalname, Alt-Text und Bildunterschrift
 * @param type  {@code image} oder {@code document}
 * @param month {@code YYYY-MM} (UTC)
 * @param ids   nur diese Medien (Auflösung ausgewählter IDs im Auswahl-Dialog)
 */
public record MediaSearch(String q, String type, String month, Collection<UUID> ids) {

    private static final char ESCAPE = '\\';

    /** Erlaubte Sortierungen; alles andere wird abgelehnt. */
    private static final Map<String, Sort> SORTS = Map.of(
            "createdAt,desc", Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")),
            "createdAt,asc", Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id")),
            "title,asc", Sort.by(Sort.Order.asc("title").ignoreCase(), Sort.Order.asc("id")),
            "size,desc", Sort.by(Sort.Order.desc("size"), Sort.Order.desc("id"))
    );

    public static Sort sort(String sort) {
        if (sort == null || sort.isBlank()) {
            return SORTS.get("createdAt,desc");
        }
        Sort result = SORTS.get(sort.replace(" ", ""));
        if (result == null) {
            throw BusinessException.of("error.media.invalidSort", sort);
        }
        return result;
    }

    public Specification<Media> toSpecification() {
        return (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String pattern = "%" + escapeLike(q.trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.<String>get("title")), pattern, ESCAPE),
                        cb.like(cb.lower(root.<String>get("originalName")), pattern, ESCAPE),
                        cb.like(cb.lower(cb.coalesce(root.<String>get("altText"), "")), pattern, ESCAPE),
                        cb.like(cb.lower(cb.coalesce(root.<String>get("caption"), "")), pattern, ESCAPE)));
            }
            if (type != null && !type.isBlank()) {
                switch (type) {
                    case "image" -> predicates.add(cb.like(root.<String>get("mimeType"), "image/%"));
                    case "document" -> predicates.add(cb.notLike(root.<String>get("mimeType"), "image/%"));
                    default -> throw BusinessException.of("error.media.invalidType", type);
                }
            }
            if (month != null && !month.isBlank()) {
                YearMonth ym = parseMonth(month);
                predicates.add(cb.between(root.<Instant>get("createdAt"),
                        ym.atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC),
                        ym.plusMonths(1).atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC).minusNanos(1)));
            }
            if (ids != null && !ids.isEmpty()) {
                predicates.add(root.get("id").in(ids));
            }
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    }

    private static YearMonth parseMonth(String month) {
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException e) {
            throw BusinessException.of("error.media.invalidMonth", month);
        }
    }

    static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
