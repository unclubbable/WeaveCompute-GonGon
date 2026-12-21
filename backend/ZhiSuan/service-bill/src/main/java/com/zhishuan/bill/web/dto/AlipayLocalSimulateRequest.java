package com.zhishuan.bill.web.dto;

import javax.validation.constraints.NotBlank;

public class AlipayLocalSimulateRequest {

    @NotBlank(message = "outTradeNo 不能为空")
    private String outTradeNo;

    public String getOutTradeNo() { return outTradeNo; }
    public void setOutTradeNo(String outTradeNo) { this.outTradeNo = outTradeNo; }
}
