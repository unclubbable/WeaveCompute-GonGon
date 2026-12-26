package com.zhishuan.model.web;

import com.zhishuan.common.result.Result;
import com.zhishuan.model.service.AdminChatRoundService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理端只读：按 requestId 取一轮问答。权限由 ModelAdminPathPermSupport 按路径校验，
 * 不在此处加会绕过兼容规则的严格 @RequirePerm。
 */
@RestController
@RequestMapping("/api/model/admin")
public class AdminChatRoundController {

    private final AdminChatRoundService adminChatRoundService;

    public AdminChatRoundController(AdminChatRoundService adminChatRoundService) {
        this.adminChatRoundService = adminChatRoundService;
    }

    @GetMapping("/chat-round")
    public Result<Map<String, Object>> chatRound(@RequestParam(required = false) String requestId,
                                                 @RequestParam(required = false) Long sessionId) {
        if ((requestId == null || requestId.trim().isEmpty()) && sessionId != null) {
            return Result.ok(adminChatRoundService.getSession(sessionId));
        }
        return Result.ok(adminChatRoundService.getRound(requestId));
    }
}
