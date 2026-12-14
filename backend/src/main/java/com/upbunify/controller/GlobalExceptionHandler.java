package com.upbunify.controller;

import com.upbunify.exception.AlreadyReportedException;
import com.upbunify.exception.EmailDomainNotAllowedException;
import com.upbunify.exception.EmailNotVerifiedException;
import com.upbunify.exception.ForbiddenException;
import com.upbunify.exception.ImageSizeExceededException;
import com.upbunify.exception.RateLimitExceededException;
import com.upbunify.exception.ResourceNotFoundException;
import com.upbunify.exception.UnauthorizedException;
import com.upbunify.exception.VerificationCodeException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;
import java.util.UUID;

/**
 * Toate erorile pleacă în format ProblemDetail (RFC 9457), cu un câmp {@code code} stabil pe care frontend-ul îl traduce.
 * Excepțiile standard Spring MVC (rută inexistentă, metodă greșită, parametru lipsă...) le tratează clasa de bază.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String FILE_TOO_LARGE = "The file is too large: photos can be up to 5 MB, material files up to 10 MB.";

    public record FieldError(String field, String message) {}

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldError> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldError(error.getField(), error.getDefaultMessage()))
                .toList();
        LOGGER.warn("Validation error on {}: {}", path(request), errors);

        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Datele furnizate nu sunt valide");
        problem.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(problem);
    }

    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(
            MaxUploadSizeExceededException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        LOGGER.warn("Multipart upload rejected on {}: {}", path(request), exception.getMessage());
        return ResponseEntity.badRequest().body(problem(HttpStatus.BAD_REQUEST, "FILE_TOO_LARGE", FILE_TOO_LARGE));
    }

    /** Pune {@code code} și pe erorile create de clasa de bază (ex. NOT_FOUND, METHOD_NOT_ALLOWED). */
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        if (body instanceof ProblemDetail problem
                && (problem.getProperties() == null || !problem.getProperties().containsKey("code"))) {
            HttpStatus status = HttpStatus.resolve(statusCode.value());
            problem.setProperty("code", status != null ? status.name() : "ERROR");
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        String message = "Invalid request parameter";
        if (exception.getRequiredType() != null && UUID.class.isAssignableFrom(exception.getRequiredType())) {
            message = "Invalid UUID format for parameter: " + exception.getName();
        } else if (exception.getName() != null) {
            message = "Invalid value for parameter: " + exception.getName();
        }
        LOGGER.warn("Type mismatch on {}: {}", request.getRequestURI(), message);
        return problem(HttpStatus.BAD_REQUEST, "BAD_REQUEST", message);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException exception, HttpServletRequest request) {
        LOGGER.warn("Resource not found on {}: {}", request.getRequestURI(), exception.getMessage());
        return problem(HttpStatus.NOT_FOUND, "NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler(ForbiddenException.class)
    public ProblemDetail handleForbidden(ForbiddenException exception, HttpServletRequest request) {
        LOGGER.warn("Forbidden on {}: {}", request.getRequestURI(), exception.getMessage());
        return problem(HttpStatus.FORBIDDEN, "FORBIDDEN", exception.getMessage());
    }

    @ExceptionHandler(AlreadyReportedException.class)
    public ProblemDetail handleAlreadyReported(AlreadyReportedException exception, HttpServletRequest request) {
        LOGGER.warn("Duplicate report on {}", request.getRequestURI());
        return problem(HttpStatus.CONFLICT, "ALREADY_REPORTED", exception.getMessage());
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ProblemDetail handleUnauthorized(UnauthorizedException exception, HttpServletRequest request) {
        LOGGER.warn("Unauthorized on {}: {}", request.getRequestURI(), exception.getMessage());
        return problem(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", exception.getMessage());
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ProblemDetail handleRateLimitExceeded(RateLimitExceededException exception, HttpServletRequest request) {
        LOGGER.warn("Rate limit exceeded on {}: {}", request.getRequestURI(), exception.getMessage());
        return problem(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED", exception.getMessage());
    }

    @ExceptionHandler(EmailDomainNotAllowedException.class)
    public ProblemDetail handleEmailDomainNotAllowed(EmailDomainNotAllowedException exception, HttpServletRequest request) {
        LOGGER.warn("Registration with a non-UPB email on {}", request.getRequestURI());
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "EMAIL_DOMAIN_NOT_ALLOWED", exception.getMessage());
    }

    @ExceptionHandler(EmailNotVerifiedException.class)
    public ProblemDetail handleEmailNotVerified(EmailNotVerifiedException exception, HttpServletRequest request) {
        LOGGER.warn("Login before the email was confirmed on {}", request.getRequestURI());
        ProblemDetail problem = problem(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", exception.getMessage());
        problem.setProperty("verificationId", exception.getVerificationId());
        problem.setProperty("email", exception.getEmail());
        return problem;
    }

    @ExceptionHandler(VerificationCodeException.class)
    public ProblemDetail handleVerificationCode(VerificationCodeException exception, HttpServletRequest request) {
        LOGGER.warn("Verification code refused on {}: {}", request.getRequestURI(), exception.getCode());
        return problem(HttpStatus.BAD_REQUEST, exception.getCode(), exception.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleBadRequest(IllegalArgumentException exception, HttpServletRequest request) {
        LOGGER.warn("Bad request on {}: {}", request.getRequestURI(), exception.getMessage());

        String message = exception.getMessage() != null ? exception.getMessage() : "Bad request";
        if (message.toLowerCase().contains("already exists")) {
            return problem(HttpStatus.CONFLICT, "CONFLICT", message);
        }
        if (message.toLowerCase().contains("not found")) {
            return problem(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
        }
        return problem(HttpStatus.BAD_REQUEST, "BAD_REQUEST", message);
    }

    // Două cereri simultane trec amândouă de verificarea „există deja?”; a doua se lovește de UNIQUE.
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException exception, HttpServletRequest request) {
        LOGGER.warn("Data integrity violation on {}: {}", request.getRequestURI(), exception.getMostSpecificCause().getMessage());
        return problem(HttpStatus.CONFLICT, "CONFLICT", "The request conflicts with existing data");
    }

    @ExceptionHandler(SecurityException.class)
    public ProblemDetail handleSecurityException(SecurityException exception, HttpServletRequest request) {
        LOGGER.warn("Security exception on {}: {}", request.getRequestURI(), exception.getMessage());
        return problem(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", exception.getMessage());
    }

    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuthenticationException(AuthenticationException exception, HttpServletRequest request) {
        LOGGER.warn("Authentication failed on {}: {}", request.getRequestURI(), exception.getMessage());
        return problem(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", exception.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException exception, HttpServletRequest request) {
        LOGGER.warn("Access denied on {}: {}", request.getRequestURI(), exception.getMessage());
        return problem(HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied");
    }

    // Fișierele prea mari ajung la handleMaxUploadSizeExceededException; aici rămân formularele stricate.
    @ExceptionHandler(MultipartException.class)
    public ProblemDetail handleMultipartException(MultipartException exception, HttpServletRequest request) {
        LOGGER.warn("Multipart upload rejected on {}: {}", request.getRequestURI(), exception.getMessage());
        return problem(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "The upload could not be read. Send it again as a multipart form.");
    }

    @ExceptionHandler(ImageSizeExceededException.class)
    public ProblemDetail handleImageSizeExceeded(ImageSizeExceededException exception, HttpServletRequest request) {
        LOGGER.warn("Image size limit exceeded on {}", request.getRequestURI());
        return problem(HttpStatus.BAD_REQUEST, "FILE_TOO_LARGE", FILE_TOO_LARGE);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGenericException(Exception exception, HttpServletRequest request) {
        LOGGER.error("Unexpected error on {}: {}", request.getRequestURI(), exception.getMessage(), exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", "An unexpected error occurred");
    }

    // Câmpul instance (calea cererii) îl completează Spring când scrie răspunsul.
    private static ProblemDetail problem(HttpStatus status, String code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        return problem;
    }

    private static String path(WebRequest request) {
        return ((ServletWebRequest) request).getRequest().getRequestURI();
    }
}
