package de.patrick.schmidt.blogcms.common;

import de.patrick.schmidt.blogcms.common.exception.*;
import de.patrick.schmidt.blogcms.i18n.Messages;
import de.patrick.schmidt.blogcms.redirect.SlugMovedException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.query.PathException;
import org.hibernate.query.sqm.PathElementException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.InvalidFormatException;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final Messages messages;

    /** Löst einen Message-Key (falls vorhanden) lokalisiert auf, sonst der fertige Text. */
    private String localize(LocalizedException ex) {
        return ex.getMessageKey() != null ? messages.get(ex.getMessageKey(), ex.getArgs()) : ex.getMessage();
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of(404, "Not Found", ErrorCode.NOT_FOUND, localize(ex), req.getRequestURI()));
    }

    /** Alter Slug: Themes leiten clientseitig auf {@code slug} um (ADR-024 Kapitel 8). */
    @ExceptionHandler(SlugMovedException.class)
    public ResponseEntity<ErrorResponse> handleMoved(SlugMovedException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.moved(messages.get("error.slug.moved", ex.getSlug()), req.getRequestURI(), ex.getSlug()));
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ErrorResponse> handleConflict(ConflictException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ErrorResponse.of(409, "Conflict", ErrorCode.DUPLICATE_RESOURCE, localize(ex), req.getRequestURI()));
    }

    @ExceptionHandler(InvalidStatusTransitionException.class)
    public ResponseEntity<ErrorResponse> handleStatusTransition(InvalidStatusTransitionException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ErrorResponse.of(409, "Conflict", ErrorCode.STATUS_TRANSITION_INVALID, localize(ex), req.getRequestURI()));
    }

    @ExceptionHandler(PasswordChangeRequiredException.class)
    public ResponseEntity<ErrorResponse> handlePasswordChangeRequired(PasswordChangeRequiredException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ErrorResponse.of(403, "Forbidden", ErrorCode.PASSWORD_CHANGE_REQUIRED, localize(ex), req.getRequestURI()));
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ErrorResponse> handleForbiddenBusiness(ForbiddenException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ErrorResponse.of(403, "Forbidden", ErrorCode.FORBIDDEN, localize(ex), req.getRequestURI()));
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.of(400, "Bad Request", ErrorCode.MALFORMED_REQUEST, localize(ex), req.getRequestURI()));
    }

    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ErrorResponse> handleTooManyRequests(TooManyRequestsException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .body(ErrorResponse.of(429, "Too Many Requests", ErrorCode.TOO_MANY_REQUESTS, localize(ex), req.getRequestURI()));
    }

    @ExceptionHandler(AuthenticationFailedException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationFailed(AuthenticationFailedException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ErrorResponse.of(401, "Unauthorized", ErrorCode.UNAUTHENTICATED, localize(ex), req.getRequestURI()));
    }

    /** Unique-/FK-Verletzungen, die keine Service-Prüfung abgefangen hat (ADR-015: 409 statt 500). */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ErrorResponse.of(409, "Conflict", ErrorCode.DUPLICATE_RESOURCE, messages.get("error.conflict.integrity"), req.getRequestURI()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        List<ErrorResponse.FieldError> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new ErrorResponse.FieldError(fe.getField(), toFieldCode(fe.getCode()), fe.getDefaultMessage()))
                .toList();
        return validationFailed(fieldErrors, req);
    }

    /** Fachliche Validierung mit Feldpfaden, z. B. Sektionen und Menübäume (ADR-020). */
    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ErrorResponse> handleDomainValidation(ValidationException ex, HttpServletRequest req) {
        List<ErrorResponse.FieldError> fieldErrors = ex.getViolations().stream()
                .map(v -> new ErrorResponse.FieldError(v.field(), v.code(), messages.get(v.messageKey(), v.args())))
                .toList();
        return validationFailed(fieldErrors, req);
    }

    /** Ungültiger Enum-Wert im Body → VALIDATION_FAILED/ENUM_INVALID, sonst MALFORMED_REQUEST (ADR-015). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleNotReadable(HttpMessageNotReadableException ex, HttpServletRequest req) {
        if (ex.getMostSpecificCause() instanceof InvalidFormatException ife
                && ife.getTargetType() != null && ife.getTargetType().isEnum()) {
            String field = ife.getPath().stream()
                    .map(JacksonException.Reference::getPropertyName)
                    .filter(Objects::nonNull)
                    .collect(Collectors.joining("."));
            return validationFailed(List.of(enumInvalid(field, ife.getTargetType())), req);
        }
        return malformed(req);
    }

    /** Ungültiger Pfad-/Query-Parameter, z. B. keine UUID oder unbekannter Status. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest req) {
        if (ex.getRequiredType() != null && ex.getRequiredType().isEnum()) {
            return validationFailed(List.of(enumInvalid(ex.getName(), ex.getRequiredType())), req);
        }
        return malformed(req);
    }

    @ExceptionHandler({
            MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class,
            MultipartException.class,
            PropertyReferenceException.class   // unbekanntes Feld in ?sort=
    })
    public ResponseEntity<ErrorResponse> handleMalformed(Exception ex, HttpServletRequest req) {
        return malformed(req);
    }

    /** Unbekanntes Sortierfeld bei @Query-Abfragen; andere API-Usage-Fehler bleiben 500. */
    @ExceptionHandler(InvalidDataAccessApiUsageException.class)
    public ResponseEntity<ErrorResponse> handleApiUsage(InvalidDataAccessApiUsageException ex, HttpServletRequest req) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof PathException || t instanceof PathElementException) {
                return malformed(req);
            }
        }
        return handleGeneric(ex, req);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of(404, "Not Found", ErrorCode.NOT_FOUND, messages.get("error.not_found"), req.getRequestURI()));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(ErrorResponse.of(405, "Method Not Allowed", ErrorCode.MALFORMED_REQUEST, messages.get("error.method_not_allowed"), req.getRequestURI()));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(ErrorResponse.of(415, "Unsupported Media Type", ErrorCode.UNSUPPORTED_MEDIA_TYPE, messages.get("error.content_type_not_supported"), req.getRequestURI()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUpload(MaxUploadSizeExceededException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(ErrorResponse.of(413, "Payload Too Large", ErrorCode.PAYLOAD_TOO_LARGE, messages.get("error.upload_too_large"), req.getRequestURI()));
    }

    @ExceptionHandler(TokenExpiredException.class)
    public ResponseEntity<ErrorResponse> handleTokenExpired(TokenExpiredException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ErrorResponse.of(401, "Unauthorized", ErrorCode.TOKEN_EXPIRED, messages.get("error.auth.tokenExpired"), req.getRequestURI()));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuth(AuthenticationException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ErrorResponse.of(401, "Unauthorized", ErrorCode.UNAUTHENTICATED, messages.get("error.auth.unauthenticated"), req.getRequestURI()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleForbidden(AccessDeniedException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ErrorResponse.of(403, "Forbidden", ErrorCode.FORBIDDEN, messages.get("error.forbidden"), req.getRequestURI()));
    }

    @ExceptionHandler(PayloadTooLargeException.class)
    public ResponseEntity<ErrorResponse> handlePayloadTooLarge(PayloadTooLargeException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(ErrorResponse.of(413, "Payload Too Large", ErrorCode.PAYLOAD_TOO_LARGE, localize(ex), req.getRequestURI()));
    }

    @ExceptionHandler(UnsupportedMediaTypeException.class)
    public ResponseEntity<ErrorResponse> handleUnsupportedMediaType(UnsupportedMediaTypeException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(ErrorResponse.of(415, "Unsupported Media Type", ErrorCode.UNSUPPORTED_MEDIA_TYPE, localize(ex), req.getRequestURI()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception ex, HttpServletRequest req) {
        log.error("Unhandled exception on {} {}", req.getMethod(), req.getRequestURI(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.of(500, "Internal Server Error", ErrorCode.INTERNAL_ERROR, messages.get("error.internal"), req.getRequestURI()));
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private ResponseEntity<ErrorResponse> validationFailed(List<ErrorResponse.FieldError> fieldErrors, HttpServletRequest req) {
        String message = messages.get("error.validation_failed", fieldErrors.size());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.withFields(400, "Bad Request", ErrorCode.VALIDATION_FAILED, message, req.getRequestURI(), fieldErrors));
    }

    private ResponseEntity<ErrorResponse> malformed(HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.of(400, "Bad Request", ErrorCode.MALFORMED_REQUEST, messages.get("error.malformed_request"), req.getRequestURI()));
    }

    private ErrorResponse.FieldError enumInvalid(String field, Class<?> enumType) {
        String allowed = Arrays.stream(enumType.getEnumConstants()).map(Object::toString).collect(Collectors.joining(", "));
        return new ErrorResponse.FieldError(field, "ENUM_INVALID", messages.get("error.field.enumInvalid", allowed));
    }

    /** Bean-Validation-Code (z. B. {@code NotBlank}) → Feld-Fehlercode aus ADR-015 ({@code NOT_BLANK}). */
    static String toFieldCode(String constraint) {
        if (constraint == null) {
            return null;
        }
        return constraint.replaceAll("([a-z])([A-Z])", "$1_$2").toUpperCase(Locale.ROOT);
    }
}
