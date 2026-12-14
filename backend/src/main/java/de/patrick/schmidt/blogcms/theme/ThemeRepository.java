package de.patrick.schmidt.blogcms.theme;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ThemeRepository extends JpaRepository<Theme, String> {

    List<Theme> findAllByOrderByNameAsc();
}
