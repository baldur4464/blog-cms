package de.patrick.schmidt.blogcms.site;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SiteSettingRepository extends JpaRepository<SiteSetting, String> {

    /** Alle Einstellungen eines Namensraums, z. B. {@code site.} (nativ, da {@code key} in JPQL reserviert ist). */
    @Query(value = "SELECT * FROM site_setting WHERE key LIKE :prefix || '%'", nativeQuery = true)
    List<SiteSetting> findByKeyPrefix(@Param("prefix") String prefix);
}
