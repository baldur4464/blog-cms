package de.patrick.schmidt.blogcms.bootstrap;

import de.patrick.schmidt.blogcms.config.BootstrapProperties;
import de.patrick.schmidt.blogcms.user.Role;
import de.patrick.schmidt.blogcms.user.User;
import de.patrick.schmidt.blogcms.user.UserRepository;
import de.patrick.schmidt.blogcms.user.UserStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class BootstrapRunner implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final BootstrapProperties properties;

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled()) return;
        String password = properties.getAdmin().getPassword();
        if (password == null || password.isBlank()) {
            // Ohne Passwort richtet der Assistent den ersten Admin ein (ADR-026 Kapitel 6)
            log.debug("Bootstrap: no BOOTSTRAP_ADMIN_PASSWORD set, skipping.");
            return;
        }
        if (userRepository.existsByRole(Role.ADMIN)) {
            flagAdminsStillUsingBootstrapPassword();
            log.debug("Bootstrap: Admin already exists, skipping.");
            return;
        }

        User admin = User.builder()
                .username(properties.getAdmin().getUsername())
                .email(properties.getAdmin().getEmail())
                .password(passwordEncoder.encode(password))
                .role(Role.ADMIN)
                .status(UserStatus.ACTIVE)
                .mustChangePassword(true)   // ADR-009 Patch: erzwungener Passwortwechsel
                .build();

        userRepository.save(admin);
        log.info("Bootstrap: Initial admin user '{}' created.", admin.getUsername());
    }

    /**
     * Bestehende Installationen (vor ADR-009 Patch): Admins, die noch das konfigurierte
     * Bootstrap-Passwort verwenden, müssen es beim nächsten Login ändern.
     */
    private void flagAdminsStillUsingBootstrapPassword() {
        String bootstrapPassword = properties.getAdmin().getPassword();
        for (User admin : userRepository.findAllByRole(Role.ADMIN)) {
            if (!admin.isMustChangePassword() && passwordEncoder.matches(bootstrapPassword, admin.getPassword())) {
                admin.setMustChangePassword(true);
                userRepository.save(admin);
                log.warn("Bootstrap: Admin '{}' still uses the bootstrap password; password change will be enforced.",
                        admin.getUsername());
            }
        }
    }
}
