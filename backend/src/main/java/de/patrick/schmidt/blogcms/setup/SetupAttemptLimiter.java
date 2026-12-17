package de.patrick.schmidt.blogcms.setup;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Höchstens {@value #MAX_FAILURES} falsche Setup-Tokens je Minute und IP-Adresse (ADR-026 Kapitel 6).
 * Im Speicher genügt: Der Assistent ist nur bis zur Einrichtung offen, und ein Neustart erzeugt
 * ohne {@code SETUP_TOKEN} ohnehin einen neuen Token.
 */
@Component
public class SetupAttemptLimiter {

    static final int MAX_FAILURES = 10;
    static final Duration WINDOW = Duration.ofMinutes(1);
    /** Schutz gegen unbegrenztes Wachstum bei vielen Absender-Adressen. */
    private static final int MAX_TRACKED = 10_000;

    private final Map<String, Window> failures = new ConcurrentHashMap<>();
    private final Clock clock;

    public SetupAttemptLimiter() {
        this(Clock.systemUTC());
    }

    SetupAttemptLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Sekunden bis zum nächsten erlaubten Versuch, 0 = erlaubt. */
    public long retryAfterSeconds(String client) {
        Window window = failures.get(client);
        Instant now = clock.instant();
        if (window == null || window.isOver(now)) {
            return 0;
        }
        if (window.count < MAX_FAILURES) {
            return 0;
        }
        return Math.max(1, Duration.between(now, window.start.plus(WINDOW)).toSeconds());
    }

    public void recordFailure(String client) {
        Instant now = clock.instant();
        if (failures.size() >= MAX_TRACKED) {
            failures.values().removeIf(w -> w.isOver(now));
        }
        failures.compute(client, (key, window) ->
                window == null || window.isOver(now) ? new Window(now, 1) : new Window(window.start, window.count + 1));
    }

    private record Window(Instant start, int count) {
        boolean isOver(Instant now) {
            return !now.isBefore(start.plus(WINDOW));
        }
    }
}
