package de.patrick.schmidt.blogcms.link;

import de.patrick.schmidt.blogcms.category.CategoryRepository;
import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.media.MediaRepository;
import de.patrick.schmidt.blogcms.page.PageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/** Prüft gesammelte {@link ContentReferences} mit je einer Abfrage pro Inhaltstyp (ADR-020 Kapitel 4 und 8). */
@Component
@RequiredArgsConstructor
public class ContentReferenceChecker {

    private final PageRepository pageRepository;
    private final CategoryRepository categoryRepository;
    private final MediaRepository mediaRepository;

    public void check(ContentReferences refs, FieldViolations violations) {
        report(refs.pageGroups, ids -> new HashSet<>(pageRepository.findExistingGroupIds(ids)), violations);
        report(refs.categories, ids -> idsOf(categoryRepository.findAllById(ids)), violations);
        report(refs.media, ids -> idsOf(mediaRepository.findAllById(ids)), violations);
    }

    private void report(Map<String, UUID> byPath, Function<Set<UUID>, Set<UUID>> existing, FieldViolations violations) {
        if (byPath.isEmpty()) {
            return;
        }
        Set<UUID> found = existing.apply(new HashSet<>(byPath.values()));
        byPath.forEach((path, id) -> {
            if (!found.contains(id)) {
                violations.add(path, FieldViolations.NOT_FOUND, "error.field.referenceNotFound", id);
            }
        });
    }

    private static Set<UUID> idsOf(Iterable<? extends de.patrick.schmidt.blogcms.common.BaseEntity> entities) {
        Set<UUID> ids = new HashSet<>();
        entities.forEach(e -> ids.add(e.getId()));
        return ids;
    }
}
