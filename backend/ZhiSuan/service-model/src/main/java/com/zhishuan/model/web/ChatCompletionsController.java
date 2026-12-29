package com.zhishuan.model.web;

import com.zhishuan.model.security.ApiKeyPrincipal;
import com.zhishuan.model.service.ChatForwardService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import javax.servlet.http.HttpServletResponse;
import java.util.Map;

/**
 * OpenAI 兼容：非流式返回上游 JSON；stream=true 时返回 text/event-stream（SSE）。
 */
@RestController
@RequestMapping("/api/model/v1")
public class ChatCompletionsController {

    private final ChatForwardService chatForwardService;

    public ChatCompletionsController(ChatForwardService chatForwardService) {
        this.chatForwardService = chatForwardService;
    }

    @PostMapping(value = "/chat/completions", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Object chatCompletions(
            @RequestAttribute(ApiKeyPrincipal.REQUEST_ATTR) ApiKeyPrincipal principal,
            @RequestBody Map<String, Object> body,
            HttpServletResponse response) {
        if (ChatForwardService.wantsStream(body)) {
            // 必须直接返回 StreamingResponseBody（不要包进 ResponseEntity<?>），否则泛型擦除后无 converter
            response.setStatus(HttpServletResponse.SC_OK);
            response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache");
            response.setHeader(HttpHeaders.CONNECTION, "keep-alive");
            response.setHeader("X-Accel-Buffering", "no");
            StreamingResponseBody stream = chatForwardService.chatCompletionsStream(principal, body);
            return stream;
        }
        return ResponseEntity.ok(chatForwardService.chatCompletions(principal, body));
    }
}
