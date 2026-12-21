package com.zhishuan.model.web;

import com.zhishuan.common.result.Result;
import com.zhishuan.model.security.ApiKeyPrincipal;
import com.zhishuan.model.service.UserApiKeyService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/model/v1")
public class ApiKeyWhoamiController {

    private final UserApiKeyService userApiKeyService;

    public ApiKeyWhoamiController(UserApiKeyService userApiKeyService) {
        this.userApiKeyService = userApiKeyService;
    }

    @GetMapping("/key/whoami")
    public Result<Map<String, Object>> whoami(@RequestAttribute(ApiKeyPrincipal.REQUEST_ATTR) ApiKeyPrincipal principal) {
        return Result.ok(userApiKeyService.whoami(principal.getUserId(), principal.getKeyId(), principal.getKeyPrefix()));
    }
}
