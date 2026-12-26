package com.zhishuan.model.web;

import com.zhishuan.common.result.Result;
import com.zhishuan.model.service.UserApiKeyService;
import com.zhishuan.model.web.dto.StatusRequest;
import com.zhishuan.model.web.dto.CreateAdminKeyRequest;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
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

    @GetMapping("/query")
    public Result<Map<String, Object>> query(@RequestParam(required = false) Long userId,
                                             @RequestParam(required = false) String userQ,
                                             @RequestParam(required = false) Integer status,
                                             @RequestParam(required = false) String usageState,
                                             @RequestParam(required = false) String q,
                                             @RequestParam(required = false) String sort,
                                             @RequestParam(required = false) String order,
                                             @RequestParam(required = false) Integer page,
                                             @RequestParam(required = false) Integer pageSize) {
        return Result.ok(userApiKeyService.queryAdmin(
                userId, userQ, status, usageState, q, sort, order, page, pageSize
        ));
    }

    @PutMapping("/{id}/status")
    public Result<Map<String, Object>> status(@PathVariable long id,
                                              @Validated @RequestBody StatusRequest req) {
        return Result.ok(userApiKeyService.setStatusAdmin(id, req.getStatus()));
    }

    @PostMapping
    public Result<Map<String, Object>> create(@RequestBody CreateAdminKeyRequest req) {
        return Result.ok(userApiKeyService.createAdmin(
                req == null ? null : req.getUserId(),
                req == null ? null : req.getTitle(),
                req == null ? null : req.getRemark()));
    }

    @PostMapping("/{id}/reset")
    public Result<Map<String, Object>> reset(@PathVariable long id) {
        return Result.ok(userApiKeyService.resetAdmin(id));
    }

    @DeleteMapping("/{id}")
    public Result<Map<String, Object>> delete(@PathVariable long id) {
        return Result.ok(userApiKeyService.deleteAdmin(id));
    }
}
