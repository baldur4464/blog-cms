package de.patrick.schmidt.blogcms.site;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/** Zugriff auf installationsweite Einstellungen (ADR-020 Kapitel 5). */
@Service
@RequiredArgsConstructor
public class SiteSettingService {

    /** Translation-Group der Startseite. */
    public static final String HOME_PAGE_GROUP_ID = "home.page_group_id";

    private final SiteSettingRepository repository;

    @Transactional(readOnly = true)
    public Optional<String> get(String key) {
        return repository.findById(key).map(SiteSetting::getValue);
    }

    @Transactional
    public void set(String key, String value) {
        SiteSetting setting = repository.findById(key)
                .orElseGet(() -> SiteSetting.builder().key(key).build());
        setting.setValue(value);
        repository.save(setting);
    }

    @Transactional
    public void remove(String key) {
        repository.deleteById(key);
    }

    @Transactional(readOnly = true)
    public Optional<UUID> getHomePageGroupId() {
        return get(HOME_PAGE_GROUP_ID).map(UUID::fromString);
    }
}
