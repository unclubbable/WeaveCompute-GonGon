package com.zhishuan.model.web;

import com.zhishuan.common.result.Result;
import com.zhishuan.model.service.UserApiKeyService;
import com.zhishuan.model.web.dto.StatusRequest;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/model/admin/keys")
public class AdminUserApiKeyController {

    private final UserApiKeyService userApiKeyService;

    public AdminUserApiKeyController(UserApiKeyService userApiKeyService) {
        this.userApiKeyService = userApiKeyService;
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) Long userId,
                                                  @RequestParam(required = false) Integer status,
                                                  @RequestParam(required = false) Integer limit) {
        return Result.ok(userApiKeyService.listAdmin(userId, status, limit));
    }

    @PutMapping("/{id}/status")
    public Result<Map<String, Object>> status(@PathVariable long id,
                                              @Validated @RequestBody StatusRequest req) {
        return Result.ok(userApiKeyService.setStatusAdmin(id, req.getStatus()));
    }
}
