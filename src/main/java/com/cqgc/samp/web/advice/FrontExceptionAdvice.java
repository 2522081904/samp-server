package com.cqgc.samp.web.advice;

import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.FrontResult;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.stream.Collectors;

/**
 * BFF 专用异常处理。
 *
 * <p><b>两条硬约束：</b>
 * <ol>
 *   <li>所有异常一律返回 <b>HTTP 200</b>，真正的错误码放在 {@code body.code}。
 *       前端 {@code request.js} 只在 HTTP 层判通断，业务错误只认 body.code，
 *       如果这里返回 401/500，前端会走进「网络错误」分支而不是它自己写好的提示逻辑。</li>
 *   <li>只作用于 {@code com.cqgc.samp.web} 包（legacy 的 13 个控制器不受影响），
 *       并且优先级高于 legacy 那个全局的 {@code GlobalExceptionHandler}，
 *       否则它会先接住异常并返回带真实状态码的 ResponseEntity。</li>
 * </ol>
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "com.cqgc.samp.web")
public class FrontExceptionAdvice {

    private static final int CODE_PARAM = 40001;
    private static final int CODE_SERVER = 50001;

    /** 业务异常：错误码与文案都由端点决定 */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<FrontResult<Void>> handleBiz(BizException ex) {
        log.warn("BFF 业务异常: code={}, message={}", ex.getCode(), ex.getMessage());
        return ok200(FrontResult.fail(ex.getCode(), ex.getMessage()));
    }

    /** @Valid 校验失败（@RequestBody） */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<FrontResult<Void>> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(FrontExceptionAdvice::describe)
                .collect(Collectors.joining("；"));
        return paramError(message);
    }

    /** 表单/查询参数绑定失败 */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<FrontResult<Void>> handleBind(BindException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(FrontExceptionAdvice::describe)
                .collect(Collectors.joining("；"));
        return paramError(message);
    }

    /** 方法参数上的 @Validated / @RequestParam 约束失败 */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<FrontResult<Void>> handleConstraintViolation(ConstraintViolationException ex) {
        String message = ex.getConstraintViolations() == null ? null : ex.getConstraintViolations().stream()
                .map(FrontExceptionAdvice::describe)
                .collect(Collectors.joining("；"));
        return paramError(message);
    }

    /** 请求体缺失或 JSON 语法错误 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<FrontResult<Void>> handleNotReadable(HttpMessageNotReadableException ex) {
        log.warn("BFF 请求体解析失败: {}", ex.getMessage());
        return paramError("请求体格式不正确");
    }

    /** 缺少必填 query 参数 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<FrontResult<Void>> handleMissingParam(MissingServletRequestParameterException ex) {
        return paramError("缺少必填参数：" + ex.getParameterName());
    }

    /** query 参数类型不匹配，如 page=abc */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<FrontResult<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return paramError("参数 " + ex.getName() + " 格式不正确");
    }

    /** 兜底：任何未预期异常都不向上抛，统一 50001 + HTTP 200 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<FrontResult<Void>> handleException(Exception ex) {
        log.error("BFF 未处理异常", ex);
        String detail = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
        return ok200(FrontResult.fail(CODE_SERVER, "服务器异常：" + detail));
    }

    // ---------------------------------------------------------------- 内部

    private static ResponseEntity<FrontResult<Void>> paramError(String message) {
        String text = (message == null || message.isBlank()) ? "请求参数不合法" : message;
        return ok200(FrontResult.fail(CODE_PARAM, text));
    }

    /** 强制 HTTP 200：BFF 的错误靠 body.code 表达 */
    private static ResponseEntity<FrontResult<Void>> ok200(FrontResult<Void> body) {
        return ResponseEntity.status(HttpStatus.OK).body(body);
    }

    private static String describe(FieldError error) {
        String message = error.getDefaultMessage();
        return error.getField() + (message == null || message.isBlank() ? " 不合法" : " " + message);
    }

    private static String describe(ConstraintViolation<?> violation) {
        String property = violation.getPropertyPath() == null ? "" : violation.getPropertyPath().toString();
        String message = violation.getMessage();
        return property + (message == null ? " 不合法" : " " + message);
    }
}
