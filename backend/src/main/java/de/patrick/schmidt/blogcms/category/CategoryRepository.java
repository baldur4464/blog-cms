package de.patrick.schmidt.blogcms.category;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    /** Entkoppelt alle Posts von der Kategorie vor deren Löschung (ADR-004 Patch 2). */
    @Modifying
    @Query(value = "UPDATE posts SET category_id = NULL WHERE category_id = :categoryId", nativeQuery = true)
    int detachPosts(@Param("categoryId") UUID categoryId);
}
