package de.patrick.schmidt.blogcms.security;

import de.patrick.schmidt.blogcms.common.exception.PasswordChangeRequiredException;
import de.patrick.schmidt.blogcms.user.User;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;

/**
 * Sperrt die Admin-API für Benutzer mit erzwungenem Passwortwechsel (ADR-009 Patch).
 * Erlaubt bleibt nur der eigene Passwortwechsel; /api/auth/** liegt ohnehin außerhalb.
 * Quelle ist der aus der DB geladene Benutzer, nicht der Token-Claim.
 */
@Component
public class PasswordChangeRequiredFilter extends OncePerRequestFilter {

    static final String ADMIN_PREFIX = "/api/admin/";
    static final String OWN_PASSWORD_PATH = "/api/admin/v1/users/me/password";

    private final HandlerExceptionResolver resolver;

    public PasswordChangeRequiredFilter(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        this.resolver = resolver;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (mustChangePassword() && isBlocked(request)) {
            resolver.resolveException(request, response, null,
                    PasswordChangeRequiredException.of("error.auth.passwordChangeRequired"));
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean mustChangePassword() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof User user && user.isMustChangePassword();
    }

    static boolean isBlocked(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!path.startsWith(ADMIN_PREFIX)) {
            return false;
        }
        return !("PUT".equals(request.getMethod()) && OWN_PASSWORD_PATH.equals(path));
    }
}
