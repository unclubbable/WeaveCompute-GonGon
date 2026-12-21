package com.zhishuan.bill.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "zhishuan.alipay")
public class AlipayProperties {

    private String appId = "CHANGE_ME";
    private String privateKey = "CHANGE_ME";
    private String alipayPublicKey = "CHANGE_ME";
    private String serverUrl = "https://openapi-sandbox.dl.alipaydev.com/gateway.do";
    private String notifyUrl = "http://127.0.0.1:8083/api/bill/pay/alipay/notify";
    /** 第三方应用授权 token；无则留空 */
    private String authToken = "";
    /**
     * 本地无公网回调时，允许登录用户对本笔待支付单模拟支付成功（仅联调；生产必须 false）。
     */
    private boolean allowLocalSimulate = false;

    public boolean isConfigured() {
        return notPlaceholder(appId) && notPlaceholder(privateKey) && notPlaceholder(alipayPublicKey);
    }

    private static boolean notPlaceholder(String v) {
        return v != null && !v.isBlank() && !"CHANGE_ME".equals(v.trim());
    }

    public String getAppId() { return appId; }
    public void setAppId(String appId) { this.appId = appId; }
    public String getPrivateKey() { return privateKey; }
    public void setPrivateKey(String privateKey) { this.privateKey = privateKey; }
    public String getAlipayPublicKey() { return alipayPublicKey; }
    public void setAlipayPublicKey(String alipayPublicKey) { this.alipayPublicKey = alipayPublicKey; }
    public String getServerUrl() { return serverUrl; }
    public void setServerUrl(String serverUrl) { this.serverUrl = serverUrl; }
    public String getNotifyUrl() { return notifyUrl; }
    public void setNotifyUrl(String notifyUrl) { this.notifyUrl = notifyUrl; }
    public String getAuthToken() { return authToken; }
    public void setAuthToken(String authToken) { this.authToken = authToken; }
    public boolean isAllowLocalSimulate() { return allowLocalSimulate; }
    public void setAllowLocalSimulate(boolean allowLocalSimulate) { this.allowLocalSimulate = allowLocalSimulate; }
}
