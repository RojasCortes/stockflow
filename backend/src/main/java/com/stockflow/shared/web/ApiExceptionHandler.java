package com.stockflow.shared.web;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Turns every error into an RFC 9457 problem response, in the language of the request. */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private final MessageSource messages;

    ApiExceptionHandler(MessageSource messages) {
        this.messages = messages;
    }

    @ExceptionHandler(BadCredentialsException.class)
    ProblemDetail badCredentials(Locale locale) {
        return problem(HttpStatus.UNAUTHORIZED, "auth.bad-credentials", locale);
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ProblemDetail> unauthenticated(Locale locale) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(problem(HttpStatus.UNAUTHORIZED, "auth.required", locale));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail accessDenied(Locale locale) {
        return problem(HttpStatus.FORBIDDEN, "auth.forbidden", locale);
    }

    @ExceptionHandler(ForbiddenException.class)
    ProblemDetail forbidden(ForbiddenException e, Locale locale) {
        return problem(HttpStatus.FORBIDDEN, e.getMessage(), locale);
    }

    @ExceptionHandler(TooManyAttemptsException.class)
    ResponseEntity<ProblemDetail> tooManyAttempts(TooManyAttemptsException e, Locale locale) {
        long seconds = Math.max(1, e.getRetryAfter().toSeconds());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(seconds))
                .body(problem(HttpStatus.TOO_MANY_REQUESTS, "auth.too-many-attempts", locale,
                        Math.ceilDiv(seconds, 60)));
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException e, Locale locale) {
        return fieldProblem(HttpStatus.CONFLICT, e.getField(), e.getMessage(), e.getArguments(), locale);
    }

    @ExceptionHandler(InvalidFieldException.class)
    ProblemDetail invalidField(InvalidFieldException e, Locale locale) {
        return fieldProblem(HttpStatus.BAD_REQUEST, e.getField(), e.getMessage(), e.getArguments(), locale);
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException e, Locale locale) {
        return problem(HttpStatus.NOT_FOUND, e.getMessage(), locale);
    }

    /** Reached when two requests race past the application checks; the database has the last word. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail integrityViolation(DataIntegrityViolationException e, Locale locale) {
        log.warn("Rejected by a database constraint", e);
        return problem(HttpStatus.CONFLICT, "request.conflict", locale);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception e, Locale locale) {
        log.error("Unexpected error", e);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "error.unexpected", locale);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> fields = new TreeMap<>();
        e.getBindingResult().getFieldErrors()
                .forEach(error -> fields.putIfAbsent(error.getField(), error.getDefaultMessage()));
        ProblemDetail body = problem(status, "request.invalid-fields", request.getLocale());
        body.setProperty("errors", fields);
        return handleExceptionInternal(e, body, headers, status, request);
    }

    private ProblemDetail problem(HttpStatusCode status, String messageKey, Locale locale, Object... arguments) {
        return ProblemDetail.forStatusAndDetail(status, messages.getMessage(messageKey, arguments, locale));
    }

    private ProblemDetail fieldProblem(HttpStatusCode status, String field, String messageKey, Object[] arguments,
            Locale locale) {
        ProblemDetail body = problem(status, messageKey, locale, arguments);
        body.setProperty("errors", Map.of(field, body.getDetail()));
        return body;
    }
}
