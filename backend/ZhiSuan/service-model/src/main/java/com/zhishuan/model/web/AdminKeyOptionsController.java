package com.zhishuan.model.web;

import com.zhishuan.common.result.Result;
import com.zhishuan.model.service.UserApiKeyService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 管理端只读：usage 页 Key 选择器。权限由 ModelAdminPathPermSupport 按路径校验。
 */
@RestController
@RequestMapping("/api/model/admin")
public class AdminKeyOptionsController {

    private final UserApiKeyService userApiKeyService;

    public AdminKeyOptionsController(UserApiKeyService userApiKeyService) {
        this.userApiKeyService = userApiKeyService;
    }

    @GetMapping("/key-options")
    public Result<List<Map<String, Object>>> keyOptions(@RequestParam(required = false) String q,
                                                        @RequestParam(required = false) Long userId,
                                                        @RequestParam(required = false) Integer limit) {
        return Result.ok(userApiKeyService.keyOptions(q, userId, limit));
    }
}
