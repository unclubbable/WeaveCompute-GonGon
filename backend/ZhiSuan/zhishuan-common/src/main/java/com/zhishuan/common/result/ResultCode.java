package com.zhishuan.common.result;

/**
 * 统一业务码。0 成功；4xxx 可预期失败；5xxx 系统。
 * 只保留当前已接线的码，后面用到再加。
 */
public enum ResultCode {

    OK(0, "成功"),

    PARAM_ERROR(4000, "参数错误"),
    UNAUTHORIZED(4010, "未登录或凭证无效"),
    FORBIDDEN(4030, "无权限"),

    LOGIN_FAIL(4024, "手机号或密码错误"),
    SMS_CODE_ERROR(4025, "验证码错误或已过期"),
    USER_DISABLED(4026, "账号已禁用"),
    BALANCE_NOT_ENOUGH(4031, "可用余额不足"),

    BUSINESS_ERROR(5000, "业务处理失败"),
    SYSTEM_ERROR(5001, "系统繁忙");

    private final int code;
    private final String msg;

    ResultCode(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    public int getCode() {
        return code;
    }

    public String getMsg() {
        return msg;
    }
}
