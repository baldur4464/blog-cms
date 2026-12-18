package de.patrick.schmidt.blogcms.link;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Sammelt beim Validieren alle Verweise auf andere Inhalte samt Feldpfad, damit deren
 * Existenz anschließend gebündelt geprüft werden kann ({@link ContentReferenceChecker}).
 */
public class ContentReferences {

    final Map<String, UUID> pageGroups = new LinkedHashMap<>();
    final Map<String, UUID> categories = new LinkedHashMap<>();
    final Map<String, UUID> media = new LinkedHashMap<>();

    public void pageGroup(String path, UUID id) {
        pageGroups.put(path, id);
    }

    public void category(String path, UUID id) {
        categories.put(path, id);
    }

    public void media(String path, UUID id) {
        media.put(path, id);
    }
}
