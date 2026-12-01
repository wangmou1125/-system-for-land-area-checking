package com.land.landcheck.config;

import com.land.landcheck.common.BizException;
import com.land.landcheck.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * 全局异常处理器。
 *
 * <p>把各类异常统一转换为 {@link Result}，保证前端始终拿到
 * {@code {code,msg,data}} 结构；业务异常不打印堆栈，未知异常记录日志。</p>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 业务异常：直接使用异常自带的错误码与提示。
     */
    @ExceptionHandler(BizException.class)
    public Result<Void> biz(BizException e) {
        return Result.error(e.getCode(), e.getMessage());
    }

    /**
     * 参数校验异常：取第一个字段错误提示返回 400。
     */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public Result<Void> valid(BindException e) {
        FieldError fe = e.getBindingResult().getFieldError();
        return Result.error(400, fe == null ? "参数校验失败" : fe.getDefaultMessage());
    }

    /**
     * 上传文件超过 Spring 配置的大小上限。
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<Void> tooLarge() {
        return Result.error(400, "上传文件超过大小限制");
    }

    /**
     * 兜底异常：记录堆栈并返回 500。
     *
     * <p>当前会把异常消息返回前端，便于开发排查；生产环境建议只返回统一话术，
     * 避免泄露 SQL、表名等内部信息。</p>
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> error(Exception e) {
        log.error("系统异常", e);
        String msg = e.getMessage();
        if (msg != null && msg.contains("Duplicate entry")) return Result.error(400, "数据已存在，请勿重复提交");
        return Result.error(500, "系统异常：" + (msg == null ? e.getClass().getSimpleName() : msg));
    }
}
