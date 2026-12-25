package com.zhishuan.model.web;

import com.zhishuan.common.result.Result;
import com.zhishuan.common.security.UserPrincipal;
import com.zhishuan.model.service.ChatSessionService;
import com.zhishuan.model.web.dto.ChatSessionCreateRequest;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/model/chat")
public class ChatSessionController {

    private final ChatSessionService chatSessionService;

    public ChatSessionController(ChatSessionService chatSessionService) {
        this.chatSessionService = chatSessionService;
    }

    @GetMapping("/sessions")
    public Result<List<Map<String, Object>>> sessions(
            @RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
            @RequestParam(defaultValue = "50") int limit) {
        return Result.ok(chatSessionService.listMine(principal.getUserId(), limit));
    }

    @PostMapping("/sessions")
    public Result<Map<String, Object>> create(
            @RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
            @Validated @RequestBody ChatSessionCreateRequest req) {
        return Result.ok(chatSessionService.create(
                principal.getUserId(), req.getModelCatalogId(), req.getTitle()
        ));
    }

    @GetMapping("/sessions/{id}/messages")
    public Result<List<Map<String, Object>>> messages(
            @RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
            @PathVariable("id") long sessionId,
            @RequestParam(defaultValue = "200") int limit) {
        return Result.ok(chatSessionService.listMessages(principal.getUserId(), sessionId, limit));
    }
}
