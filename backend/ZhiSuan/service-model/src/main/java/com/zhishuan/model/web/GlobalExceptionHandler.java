package com.zhishuan.model.web;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.Result;
import com.zhishuan.common.result.ResultCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException ex) {
        return Result.fail(ex.getCode(), ex.getMessage());
    }

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            BindException.class,
            HttpMessageNotReadableException.class,
            MissingServletRequestPartException.class,
            MissingServletRequestParameterException.class
    })
    public Result<Void> handleValid(Exception ex) {
        String msg = ResultCode.PARAM_ERROR.getMsg();
        if (ex instanceof MethodArgumentNotValidException) {
            MethodArgumentNotValidException manv = (MethodArgumentNotValidException) ex;
            if (manv.getBindingResult().getFieldError() != null) {
                msg = manv.getBindingResult().getFieldError().getDefaultMessage();
            }
        } else if (ex instanceof BindException) {
            BindException be = (BindException) ex;
            if (be.getBindingResult().getFieldError() != null) {
                msg = be.getBindingResult().getFieldError().getDefaultMessage();
            }
        } else if (ex instanceof MissingServletRequestPartException) {
            msg = "请上传文件（multipart 字段名 file）";
        } else if (ex instanceof MissingServletRequestParameterException) {
            msg = ((MissingServletRequestParameterException) ex).getMessage();
        }
        return Result.fail(ResultCode.PARAM_ERROR, msg);
    }

    @ExceptionHandler(Exception.class)
    public Result<Void> handleOther(Exception ex) {
        log.error("未处理异常", ex);
        return Result.fail(ResultCode.SYSTEM_ERROR);
    }
}
