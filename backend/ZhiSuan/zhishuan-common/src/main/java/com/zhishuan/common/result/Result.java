package com.zhishuan.common.result;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 统一响应：code / msg / data
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Result<T> {

    private int code;
    private String msg;
    private T data;

    public Result() {
    }

    public Result(int code, String msg, T data) {
        this.code = code;
        this.msg = msg;
        this.data = data;
    }

    public static <T> Result<T> ok() {
        return new Result<T>(ResultCode.OK.getCode(), ResultCode.OK.getMsg(), null);
    }

    public static <T> Result<T> ok(T data) {
        return new Result<T>(ResultCode.OK.getCode(), ResultCode.OK.getMsg(), data);
    }

    public static <T> Result<T> ok(String msg, T data) {
        return new Result<T>(ResultCode.OK.getCode(), msg, data);
    }

    public static <T> Result<T> fail(ResultCode resultCode) {
        return new Result<T>(resultCode.getCode(), resultCode.getMsg(), null);
    }

    public static <T> Result<T> fail(ResultCode resultCode, String msg) {
        return new Result<T>(resultCode.getCode(), msg, null);
    }

    public static <T> Result<T> fail(int code, String msg) {
        return new Result<T>(code, msg, null);
    }

    @JsonIgnore
    public boolean isOk() {
        return this.code == ResultCode.OK.getCode();
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMsg() {
        return msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }
}
