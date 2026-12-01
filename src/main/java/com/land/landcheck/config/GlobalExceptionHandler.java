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

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public Result<Void> biz(BizException e) {
        return Result.error(e.getCode(), e.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public Result<Void> valid(BindException e) {
        FieldError fe = e.getBindingResult().getFieldError();
        return Result.error(400, fe == null ? "参数校验失败" : fe.getDefaultMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<Void> tooLarge() {
        return Result.error(400, "上传文件超过大小限制");
    }

    @ExceptionHandler(Exception.class)
    public Result<Void> error(Exception e) {
        log.error("系统异常", e);
        String msg = e.getMessage();
        if (msg != null && msg.contains("Duplicate entry")) return Result.error(400, "数据已存在，请勿重复提交");
        return Result.error(500, "系统异常：" + (msg == null ? e.getClass().getSimpleName() : msg));
    }
}
