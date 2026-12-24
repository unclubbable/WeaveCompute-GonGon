package com.zhishuan.model.web;

import com.zhishuan.common.result.Result;
import com.zhishuan.common.security.UserPrincipal;
import com.zhishuan.model.service.UserApiKeyService;
import com.zhishuan.model.web.dto.StatusRequest;
import com.zhishuan.model.web.dto.UserApiKeyCreateRequest;
import com.zhishuan.model.web.dto.UserApiKeyUpdateRequest;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/model/key")
public class UserApiKeyController {

    private final UserApiKeyService userApiKeyService;

    public UserApiKeyController(UserApiKeyService userApiKeyService) {
        this.userApiKeyService = userApiKeyService;
    }

    @GetMapping("/mine")
    public Result<List<Map<String, Object>>> mine(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal) {
        return Result.ok(userApiKeyService.listMine(principal.getUserId()));
    }

    @PostMapping
    public Result<Map<String, Object>> create(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                              @Validated @RequestBody UserApiKeyCreateRequest req) {
        return Result.ok(userApiKeyService.create(principal.getUserId(), req.getTitle(), req.getRemark()));
    }

    @PutMapping("/{id}")
    public Result<Map<String, Object>> update(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                              @PathVariable long id,
                                              @Validated @RequestBody UserApiKeyUpdateRequest req) {
        return Result.ok(userApiKeyService.updateMeta(principal.getUserId(), id, req.getTitle(), req.getRemark()));
    }

    @PostMapping("/{id}/reset")
    public Result<Map<String, Object>> reset(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                             @PathVariable long id) {
        return Result.ok(userApiKeyService.reset(principal.getUserId(), id));
    }

    @PutMapping("/{id}/status")
    public Result<Map<String, Object>> status(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                              @PathVariable long id,
                                              @Validated @RequestBody StatusRequest req) {
        return Result.ok(userApiKeyService.setStatusMine(principal.getUserId(), id, req.getStatus()));
    }
}
