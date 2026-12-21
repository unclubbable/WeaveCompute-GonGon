package com.zhishuan.model.web;

import com.zhishuan.model.security.ApiKeyPrincipal;
import com.zhishuan.model.service.ChatForwardService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * OpenAI 兼容：成功时直接返回上游形态 JSON（非 Result 包装）。
 */
@RestController
@RequestMapping("/api/model/v1")
public class ChatCompletionsController {

    private final ChatForwardService chatForwardService;

    public ChatCompletionsController(ChatForwardService chatForwardService) {
        this.chatForwardService = chatForwardService;
    }

    @PostMapping(value = "/chat/completions", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> chatCompletions(
            @RequestAttribute(ApiKeyPrincipal.REQUEST_ATTR) ApiKeyPrincipal principal,
            @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(chatForwardService.chatCompletions(principal, body));
    }
}
