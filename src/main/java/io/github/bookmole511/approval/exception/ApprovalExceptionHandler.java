package io.github.bookmole511.approval.exception;

import io.github.bookmole511.approval.auth.UnauthorizedException;
import io.github.bookmole511.approval.dto.ApiResponse;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.util.ArrayList;
import java.util.List;

@RestControllerAdvice
public class ApprovalExceptionHandler {

    @ExceptionHandler(ApprovalNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> notFound(ApprovalNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error("NOT_FOUND", e.getMessage()));
    }

    @ExceptionHandler(ApprovalConflictException.class)
    public ResponseEntity<ApiResponse<Void>> conflict(ApprovalConflictException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.error("CONFLICT", e.getMessage()));
    }

    @ExceptionHandler(ApprovalForbiddenException.class)
    public ResponseEntity<ApiResponse<Void>> forbidden(ApprovalForbiddenException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.error("FORBIDDEN", e.getMessage()));
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ApiResponse<Void>> unauthorized(UnauthorizedException e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error("UNAUTHORIZED", e.getMessage()));
    }

    @ExceptionHandler(ApprovalValidationException.class)
    public ResponseEntity<ApiResponse<Void>> validation(ApprovalValidationException e) {
        return ResponseEntity.badRequest()
                .body(ApiResponse.error("VALIDATION_ERROR", e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> bodyValidation(MethodArgumentNotValidException e) {
        List<ApiResponse.FieldError> details = e.getBindingResult().getFieldErrors().stream()
                .map(this::toFieldError)
                .toList();
        return validationResponse(details);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> constraintValidation(ConstraintViolationException e) {
        List<ApiResponse.FieldError> details = e.getConstraintViolations().stream()
                .map(violation -> ApiResponse.FieldError.builder()
                        .field(violation.getPropertyPath().toString())
                        .message(violation.getMessage())
                        .build())
                .toList();
        return validationResponse(details);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiResponse<Void>> methodValidation(HandlerMethodValidationException e) {
        List<ApiResponse.FieldError> details = new ArrayList<>();
        for (ParameterValidationResult result : e.getParameterValidationResults()) {
            String field = result.getMethodParameter().getParameterName();
            result.getResolvableErrors().forEach(error -> details.add(ApiResponse.FieldError.builder()
                    .field(field)
                    .message(error.getDefaultMessage())
                    .build()));
        }
        return validationResponse(details);
    }

    private ResponseEntity<ApiResponse<Void>> validationResponse(List<ApiResponse.FieldError> details) {
        return ResponseEntity.badRequest()
                .body(ApiResponse.error("VALIDATION_ERROR", "요청 값이 올바르지 않습니다.", details));
    }

    private ApiResponse.FieldError toFieldError(FieldError error) {
        return ApiResponse.FieldError.builder()
                .field(error.getField())
                .message(error.getDefaultMessage())
                .build();
    }
}
