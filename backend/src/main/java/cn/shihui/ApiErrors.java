package cn.shihui;

import java.time.DateTimeException;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

@RestControllerAdvice
class ApiErrors {
  private final Logger log = LoggerFactory.getLogger(getClass());

  @ExceptionHandler(AsyncRequestNotUsableException.class)
  void disconnectedStream() {
    // The browser closed its SSE connection; the response is no longer writable.
  }

  @ExceptionHandler(ApiException.class)
  ResponseEntity<?> business(ApiException e) {
    return ResponseEntity.status(e.status)
        .contentType(MediaType.APPLICATION_JSON)
        .body(Map.of("message", e.getMessage(), "code", e.code));
  }

  @ExceptionHandler({
    MethodArgumentNotValidException.class,
    HttpMessageNotReadableException.class,
    HandlerMethodValidationException.class,
    DateTimeException.class,
    IllegalArgumentException.class
  })
  ResponseEntity<?> validation(Exception e) {
    return ResponseEntity.badRequest()
        .body(Map.of("message", "请检查填写内容、格式与长度", "code", "VALIDATION_ERROR"));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  ResponseEntity<?> constraint(Exception e) {
    return ResponseEntity.status(409)
        .body(Map.of("message", "记录重复或仍被其他数据使用，请刷新后重试", "code", "CONFLICT"));
  }

  @ExceptionHandler(TransientDataAccessException.class)
  ResponseEntity<?> retry(Exception e) {
    return ResponseEntity.status(409)
        .body(Map.of("message", "数据正在更新，请稍后重试", "code", "RETRY_REQUIRED"));
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<?> unexpected(Exception e) {
    log.error("API request failed", e);
    return ResponseEntity.internalServerError()
        .body(Map.of("message", "服务暂时不可用，请稍后重试", "code", "SERVER_ERROR"));
  }
}
