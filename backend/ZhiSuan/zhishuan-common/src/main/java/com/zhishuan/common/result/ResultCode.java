package com.zhishuan.common.result;

/**
 * 统一业务码。0 成功；4xxx 客户端/业务可预期；5xxx 系统。
 */
public enum ResultCode {

    OK(0, "成功"),

    PARAM_ERROR(4000, "参数错误"),
    UNAUTHORIZED(4010, "未登录或凭证无效"),
    FORBIDDEN(4030, "无权限"),
    NOT_FOUND(4040, "资源不存在"),

    BALANCE_NOT_ENOUGH(4021, "余额不足"),
    MODEL_UNAVAILABLE(4022, "模型不可用或未上架"),
    KEY_INVALID(4023, "API Key 无效或已禁用"),
    LOGIN_FAIL(4024, "手机号或密码错误"),
    SMS_CODE_ERROR(4025, "验证码错误或已过期"),
    USER_DISABLED(4026, "账号已禁用"),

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
