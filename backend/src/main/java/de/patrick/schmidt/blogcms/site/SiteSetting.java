package de.patrick.schmidt.blogcms.site;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

/** Installationsweite Einstellung als Key/Value (ADR-020 Kapitel 5). */
@Entity
@Table(name = "site_setting")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SiteSetting {

    @Id
    @Column(name = "key", nullable = false, length = 100)
    private String key;

    @Column(name = "value", nullable = false, columnDefinition = "TEXT")
    private String value;

    @LastModifiedDate
    @Column(nullable = false)
    private Instant updatedAt;
}
