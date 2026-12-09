package com.alibaba.craftsman.advice;

import com.alibaba.cola.dto.Response;
import com.alibaba.cola.exception.BizException;
import com.alibaba.cola.exception.SysException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Web 入口全局异常兜底处理器
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String PARAM_INVALID = "PARAM_INVALID";
    private static final String BIZ_ERROR = "BIZ_ERROR";
    private static final String SYS_ERROR = "SYS_ERROR";
    private static final String SYS_ERROR_MSG = "系统繁忙，请稍后重试";

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Response handleMethodArgumentNotValid(MethodArgumentNotValidException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        String msg = (fieldError != null && fieldError.getDefaultMessage() != null)
                ? fieldError.getDefaultMessage()
                : "请求参数校验失败";
        log.warn("参数校验失败: {}", msg);
        return Response.buildFailure(PARAM_INVALID, msg);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Response handleMissingServletRequestParameter(MissingServletRequestParameterException e) {
        String msg = "缺少必填参数: " + e.getParameterName();
        log.warn(msg);
        return Response.buildFailure(PARAM_INVALID, msg);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Response handleHttpMessageNotReadable(HttpMessageNotReadableException e) {
        log.warn("请求体格式错误: {}", e.getMessage());
        return Response.buildFailure(PARAM_INVALID, "请求体格式错误");
    }

    @ExceptionHandler(BizException.class)
    public Response handleBizException(BizException e) {
        String code = (e.getErrCode() != null && !e.getErrCode().trim().isEmpty())
                ? e.getErrCode()
                : BIZ_ERROR;
        log.warn("业务异常: errCode={}, msg={}", code, e.getMessage());
        return Response.buildFailure(code, e.getMessage());
    }

    @ExceptionHandler({SysException.class, Exception.class})
    public Response handleSystemException(Exception e) {
        log.error("系统异常", e);
        return Response.buildFailure(SYS_ERROR, SYS_ERROR_MSG);
    }
}
