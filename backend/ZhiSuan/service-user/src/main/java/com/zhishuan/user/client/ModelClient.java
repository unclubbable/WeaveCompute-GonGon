package com.zhishuan.user.client;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.Result;
import com.zhishuan.common.result.ResultCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/** service-user → service-model：删除用户时清理该用户的 Key / 会话 / 消息。 */
@Component
public class ModelClient {

    private final RestTemplate restTemplate = new RestTemplate();
    private final String baseUrl;
    private final String internalToken;

    public ModelClient(@Value("${zhishuan.model.base-url:http://127.0.0.1:8082}") String baseUrl,
                       @Value("${zhishuan.model.internal-token:${zhishuan.bill.internal-token:CHANGE_ME}}") String internalToken) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.internalToken = internalToken;
    }

    public Map<String, Object> deleteUserData(long userId) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Zhishuan-Internal-Token", internalToken);
        HttpEntity<Object> entity = new HttpEntity<>(null, headers);
        try {
            ResponseEntity<Result<Map<String, Object>>> resp = restTemplate.exchange(
                    baseUrl + "/api/model/internal/users/" + userId + "/data",
                    HttpMethod.DELETE,
                    entity,
                    new ParameterizedTypeReference<Result<Map<String, Object>>>() {}
            );
            Result<Map<String, Object>> result = resp.getBody();
            if (result == null) {
                throw new BusinessException(ResultCode.SYSTEM_ERROR, "模型服务无响应");
            }
            if (!result.isOk()) {
                throw new BusinessException(result.getCode(), result.getMsg());
            }
            return result.getData();
        } catch (BusinessException ex) {
            throw ex;
        } catch (RestClientException ex) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "模型服务不可用，无法清理该用户数据");
        }
    }
}
