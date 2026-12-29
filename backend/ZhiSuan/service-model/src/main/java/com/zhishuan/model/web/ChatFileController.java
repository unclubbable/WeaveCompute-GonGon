package com.zhishuan.model.web;

import com.zhishuan.common.result.Result;
import com.zhishuan.common.security.UserPrincipal;
import com.zhishuan.model.service.ChatFileService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * C 端问答附件：上传后正文写入 zs_file.content_b64（storage=DB），
 * biz=CHAT_UPLOAD/userId；发送后改为 CHAT_MESSAGE/messageId。下载走用户 JWT。
 */
@RestController
@RequestMapping("/api/model/chat/files")
public class ChatFileController {

    private final ChatFileService chatFileService;

    public ChatFileController(ChatFileService chatFileService) {
        this.chatFileService = chatFileService;
    }

    @PostMapping
    public Result<Map<String, Object>> upload(
            @RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
            @RequestParam("file") MultipartFile file) {
        return Result.ok(chatFileService.upload(principal.getUserId(), file));
    }

    @DeleteMapping("/{id}")
    public Result<Map<String, Object>> discard(
            @RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
            @PathVariable("id") long id) {
        return Result.ok(chatFileService.discard(principal.getUserId(), id));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Resource> download(
            @RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
            @PathVariable("id") long id) {
        ChatFileService.DownloadFile file = chatFileService.loadForDownload(principal.getUserId(), id);
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(file.contentType());
        } catch (Exception ex) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        ContentDisposition disposition = file.inline()
                ? ContentDisposition.inline().filename(file.fileName(), StandardCharsets.UTF_8).build()
                : ContentDisposition.attachment().filename(file.fileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=300")
                .body(file.resource());
    }
}
