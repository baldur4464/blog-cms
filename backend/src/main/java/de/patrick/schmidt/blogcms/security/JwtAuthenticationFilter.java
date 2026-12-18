package de.patrick.schmidt.blogcms.security;

import de.patrick.schmidt.blogcms.user.UserRepository;
import de.patrick.schmidt.blogcms.user.UserStatus;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Request-Attribut, über das der Entry Point 401 TOKEN_EXPIRED statt UNAUTHENTICATED meldet. */
    public static final String TOKEN_EXPIRED_ATTRIBUTE = JwtAuthenticationFilter.class.getName() + ".TOKEN_EXPIRED";

    private final JwtTokenProvider jwtTokenProvider;
    private final UserRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = extractToken(request);

        if (StringUtils.hasText(token)) {
            try {
                Claims claims = jwtTokenProvider.parseToken(token);
                if ("access".equals(claims.get("type", String.class))) {
                    authenticate(claims);
                }
            } catch (ExpiredJwtException e) {
                request.setAttribute(TOKEN_EXPIRED_ATTRIBUTE, true);
            } catch (JwtException | IllegalArgumentException e) {
                // Ungültiges Token: Request bleibt anonym, geschützte Pfade antworten mit 401
            }
        }

        filterChain.doFilter(request, response);
    }

    private void authenticate(Claims claims) {
        UUID userId = UUID.fromString(claims.getSubject());

        @SuppressWarnings("unchecked")
        List<String> roles = claims.get("roles", List.class);
        String role = (roles != null && !roles.isEmpty()) ? roles.get(0) : "";

        // Deaktivierte Benutzer verlieren den Zugriff sofort, nicht erst nach Ablauf des Tokens
        userRepository.findById(userId)
                .filter(user -> user.getStatus() == UserStatus.ACTIVE)
                .ifPresent(user -> {
                    var auth = new UsernamePasswordAuthenticationToken(
                            user,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + role))
                    );
                    SecurityContextHolder.getContext().setAuthentication(auth);
                });
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }
}
