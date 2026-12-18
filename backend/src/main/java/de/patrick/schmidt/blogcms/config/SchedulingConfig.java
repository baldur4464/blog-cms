package de.patrick.schmidt.blogcms.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** {@code @Scheduled}-Aufgaben, z. B. der Update-Check (ADR-025 Kapitel 8). */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
