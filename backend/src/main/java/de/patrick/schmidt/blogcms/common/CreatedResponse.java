package de.patrick.schmidt.blogcms.common;

import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

/** 201 Created mit Location-Header auf die neue Ressource (ADR-015 Kapitel 4). */
public final class CreatedResponse {

    private CreatedResponse() {}

    /** Location = aktuelle Request-URI + "/{id}", z. B. POST /api/admin/v1/tags → /api/admin/v1/tags/{id}. */
    public static <T> ResponseEntity<T> of(UUID id, T body) {
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(id)
                .toUri();
        return ResponseEntity.created(location).body(body);
    }
}
