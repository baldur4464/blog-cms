package de.patrick.schmidt.blogcms.menu;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface MenuItemRepository extends JpaRepository<MenuItem, UUID> {

    @EntityGraph(attributePaths = "translations")
    List<MenuItem> findByLocationOrderByPositionAsc(String location);

    boolean existsByLocation(String location);

    /** Positionen mit mindestens einem Eintrag. */
    @Query("SELECT DISTINCT m.location FROM MenuItem m")
    List<String> findDistinctLocations();

    /** Ein SQL-Statement; Unterpunkte und Labels entfernt die DB per ON DELETE CASCADE (V19). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM MenuItem m WHERE m.location = :location")
    void deleteAllByLocation(@Param("location") String location);
}
