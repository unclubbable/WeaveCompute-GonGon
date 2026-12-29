package com.zhishuan.model.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.repo.ChatMessageRepository;
import com.zhishuan.model.repo.ChatSessionRepository;
import com.zhishuan.model.repo.FileRepository;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Chat attachments.
 *
 * Body stored in zs_file.content_b64 (storage=DB); linked to messages via biz_type/biz_id.
 *   CHAT_UPLOAD / biz_id = userId   — uploaded, not sent yet (owner check)
 *   CHAT_MESSAGE / biz_id = messageId — attached to a persisted message
 */
@Service
public class ChatFileService {

    public static final int MAX_ATTACHMENTS = 4;
    public static final long MAX_FILE_BYTES = 10L * 1024 * 1024;

    private static final String BIZ_UPLOAD = "CHAT_UPLOAD";
    private static final String BIZ_MESSAGE = "CHAT_MESSAGE";

    private record TypeRule(String contentType, String kind) { }

    public record DownloadFile(Resource resource, String fileName, String contentType, boolean inline) { }

    /** 校验通过后的附件字节（尚未落库）。 */
    public record AllowedFile(String fileName, String contentType, String kind, byte[] bytes) { }

    private static final Map<String, TypeRule> ALLOWED = buildAllowed();

    private static Map<String, TypeRule> buildAllowed() {
        Map<String, TypeRule> m = new HashMap<>();
        m.put("png", new TypeRule("image/png", "image"));
        m.put("jpg", new TypeRule("image/jpeg", "image"));
        m.put("jpeg", new TypeRule("image/jpeg", "image"));
        m.put("webp", new TypeRule("image/webp", "image"));
        m.put("gif", new TypeRule("image/gif", "image"));
        m.put("pdf", new TypeRule("application/pdf", "file"));
        m.put("txt", new TypeRule("text/plain", "file"));
        m.put("md", new TypeRule("text/markdown", "file"));
        m.put("markdown", new TypeRule("text/markdown", "file"));
        m.put("csv", new TypeRule("text/csv", "file"));
        m.put("json", new TypeRule("application/json", "file"));
        m.put("xml", new TypeRule("application/xml", "file"));
        m.put("yaml", new TypeRule("application/x-yaml", "file"));
        m.put("yml", new TypeRule("application/x-yaml", "file"));
        m.put("log", new TypeRule("text/plain", "file"));
        m.put("rtf", new TypeRule("application/rtf", "file"));
        m.put("doc", new TypeRule("application/msword", "file"));
        m.put("docx", new TypeRule("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "file"));
        m.put("xls", new TypeRule("application/vnd.ms-excel", "file"));
        m.put("xlsx", new TypeRule("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "file"));
        m.put("ppt", new TypeRule("application/vnd.ms-powerpoint", "file"));
        m.put("pptx", new TypeRule("application/vnd.openxmlformats-officedocument.presentationml.presentation", "file"));
        return Map.copyOf(m);
    }

    private final FileRepository fileRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatSessionRepository chatSessionRepository;

    public ChatFileService(FileRepository fileRepository,
                           ChatMessageRepository chatMessageRepository,
                           ChatSessionRepository chatSessionRepository) {
        this.fileRepository = fileRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.chatSessionRepository = chatSessionRepository;
    }

    /* ---------- upload / discard ---------- */

    /**
     * 校验类型/大小/魔数并读出字节，不写库。
     * 网页问答上传与开放 API 直推上游共用。
     */
    public AllowedFile readAllowedFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请选择要上传的文件");
        }
        String original = sanitizeFileName(file.getOriginalFilename());
        String ext = extensionOf(original);
        TypeRule rule = ALLOWED.get(ext);
        if (rule == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR,
                    "不支持的文件类型；支持 JPG/PNG/WebP/GIF 图片、PDF、TXT、Markdown、CSV、JSON 与常见 Office 文档");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "单个附件不能超过 10 MB");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "文件读取失败");
        }
        if (bytes.length == 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文件内容为空");
        }
        if (bytes.length > MAX_FILE_BYTES) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "单个附件不能超过 10 MB");
        }
        validateMagic(ext, bytes);
        return new AllowedFile(original, rule.contentType(), rule.kind(), bytes);
    }

    public Map<String, Object> upload(long userId, MultipartFile file) {
        AllowedFile allowed = readAllowedFile(file);
        String contentB64 = Base64.getEncoder().encodeToString(allowed.bytes());
        long id = fileRepository.insert(
                BIZ_UPLOAD,
                userId,
                allowed.fileName(),
                allowed.contentType(),
                allowed.bytes().length,
                contentB64
        );
        return view(fileRepository.findById(id));
    }

    /** Remove a file that has not been sent yet. Attached files are immutable. */
    public Map<String, Object> discard(long userId, long fileId) {
        Map<String, Object> row = fileRepository.findById(fileId);
        if (row == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "附件不存在");
        }
        if (!BIZ_UPLOAD.equals(row.get("bizType")) || bizId(row) == null || bizId(row).longValue() != userId) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "只能移除尚未发送的附件");
        }
        fileRepository.deleteById(fileId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("deleted", true);
        out.put("id", fileId);
        return out;
    }

    /* ---------- access / download ---------- */

    public DownloadFile loadForDownload(long userId, long fileId) {
        Map<String, Object> row = requireAccessibleRow(userId, fileId);
        byte[] bytes = bytesOf(row);
        String contentType = row.get("contentType") == null
                ? "application/octet-stream"
                : String.valueOf(row.get("contentType"));
        boolean inline = kindOf(contentType).equals("image");
        return new DownloadFile(
                new ByteArrayResource(bytes),
                String.valueOf(row.get("fileName")),
                contentType,
                inline
        );
    }

    /** 开放 API / 转发：按归属读取附件字节（含 fileName、contentType）。 */
    public Map<String, Object> loadOwnedPayload(long userId, long fileId) {
        Map<String, Object> row = requireAccessibleRow(userId, fileId);
        byte[] bytes = bytesOf(row);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", ((Number) row.get("id")).longValue());
        out.put("fileName", row.get("fileName"));
        out.put("contentType", row.get("contentType") == null
                ? "application/octet-stream"
                : String.valueOf(row.get("contentType")));
        out.put("bytes", bytes);
        return out;
    }

    private Map<String, Object> requireAccessibleRow(long userId, long fileId) {
        Map<String, Object> row = fileRepository.findById(fileId);
        if (row == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "附件不存在");
        }
        String bizType = row.get("bizType") == null ? "" : String.valueOf(row.get("bizType"));
        Long bizId = bizId(row);
        if (BIZ_UPLOAD.equals(bizType)) {
            if (bizId == null || bizId.longValue() != userId) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无权访问该附件");
            }
            return row;
        }
        if (BIZ_MESSAGE.equals(bizType)) {
            if (bizId == null) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无权访问该附件");
            }
            Map<String, Object> message = chatMessageRepository.findById(bizId.longValue());
            if (message == null) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无权访问该附件");
            }
            Map<String, Object> session = chatSessionRepository.findById(((Number) message.get("sessionId")).longValue());
            if (session == null || ((Number) session.get("userId")).longValue() != userId) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无权访问该附件");
            }
            return row;
        }
        throw new BusinessException(ResultCode.FORBIDDEN, "无权访问该附件");
    }

    /* ---------- message associations ---------- */

    /** Map of messageId -> public attachment views (no base64 in API payloads). */
    public Map<Long, List<Map<String, Object>>> listForMessages(List<Long> messageIds) {
        Map<Long, List<Map<String, Object>>> out = new HashMap<>();
        if (messageIds == null || messageIds.isEmpty()) return out;
        Set<Long> distinct = new LinkedHashSet<>();
        for (Long id : messageIds) {
            if (id != null) distinct.add(id);
        }
        if (distinct.isEmpty()) return out;
        List<Map<String, Object>> rows = fileRepository.listByBiz(BIZ_MESSAGE, new ArrayList<>(distinct));
        for (Map<String, Object> row : rows) {
            Long mid = bizId(row);
            if (mid == null) continue;
            out.computeIfAbsent(mid, k -> new ArrayList<>()).add(view(row));
        }
        return out;
    }

    /** Validate that every id is an unsent upload owned by this user. */
    public List<Map<String, Object>> validateForSend(long userId, List<Long> rawIds) {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (rawIds == null || rawIds.isEmpty()) return rows;
        if (rawIds.size() > MAX_ATTACHMENTS) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "每条消息最多添加 " + MAX_ATTACHMENTS + " 个附件");
        }
        Set<Long> seen = new HashSet<>();
        for (Long id : rawIds) {
            if (id == null || id <= 0 || !seen.add(id)) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "附件列表不合法");
            }
            Map<String, Object> row = fileRepository.findById(id);
            if (row == null
                    || !BIZ_UPLOAD.equals(row.get("bizType"))
                    || bizId(row) == null
                    || bizId(row).longValue() != userId) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "附件不存在或已失效，请重新上传");
            }
            rows.add(row);
        }
        return rows;
    }

    /** Reject attachments whose kind the selected model cannot accept. */
    public void requireModelSupports(Map<String, Object> catalog, List<Map<String, Object>> files) {
        if (files == null || files.isEmpty()) return;
        String raw = catalog == null || catalog.get("inputModalities") == null
                ? ""
                : String.valueOf(catalog.get("inputModalities"));
        Set<String> mods = new HashSet<>();
        for (String part : raw.split(",")) {
            String m = part.trim().toUpperCase(Locale.ROOT);
            if (!m.isEmpty()) mods.add(m);
        }
        for (Map<String, Object> row : files) {
            String kind = kindOf(String.valueOf(row.get("contentType")));
            if ("image".equals(kind) && !mods.contains("IMAGE")) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "当前模型不支持图片输入，请更换模型或移除图片");
            }
            if ("file".equals(kind) && !mods.contains("FILE")) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "当前模型不支持文件输入，请更换模型或移除文件");
            }
        }
    }

    /** Claim uploaded files for the persisted user message. */
    public void claimForMessage(long userId, List<Map<String, Object>> files, long messageId) {
        if (files == null || files.isEmpty()) return;
        for (Map<String, Object> row : files) {
            long id = ((Number) row.get("id")).longValue();
            int changed = fileRepository.claimForChatMessage(id, userId, messageId);
            if (changed != 1) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "附件已被使用，请重新上传");
            }
        }
    }

    /**
     * Build OpenAI-compatible content parts for one user turn. Images become
     * image_url data URLs; documents become file parts with file_data.
     * Note: DeepSeek document upstream expects Files API + file_id; inline PDF may fail.
     */
    public List<Map<String, Object>> contentPartsForModel(List<Map<String, Object>> files, String text) {
        List<Map<String, Object>> parts = new ArrayList<>();
        Map<String, Object> textPart = new HashMap<>();
        textPart.put("type", "text");
        textPart.put("text", StringUtils.hasText(text) ? text : "请查看我上传的附件并作出回应。");
        parts.add(textPart);
        if (files == null) return parts;
        for (Map<String, Object> row : files) {
            byte[] bytes = bytesOf(row);
            String contentType = row.get("contentType") == null
                    ? "application/octet-stream"
                    : String.valueOf(row.get("contentType"));
            String dataUrl = "data:" + contentType + ";base64," + Base64.getEncoder().encodeToString(bytes);
            Map<String, Object> part = new HashMap<>();
            if ("image".equals(kindOf(contentType))) {
                Map<String, Object> imageUrl = new HashMap<>();
                imageUrl.put("url", dataUrl);
                part.put("type", "image_url");
                part.put("image_url", imageUrl);
            } else {
                Map<String, Object> fileObj = new HashMap<>();
                fileObj.put("filename", String.valueOf(row.get("fileName")));
                fileObj.put("file_data", dataUrl);
                part.put("type", "file");
                part.put("file", fileObj);
            }
            parts.add(part);
        }
        return parts;
    }

    /* ---------- internals ---------- */

    private static byte[] bytesOf(Map<String, Object> row) {
        Object raw = row == null ? null : row.get("contentB64");
        if (raw == null || !StringUtils.hasText(String.valueOf(raw))) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "附件文件不存在，请重新上传");
        }
        try {
            return Base64.getDecoder().decode(String.valueOf(raw).trim());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "附件数据损坏，请重新上传");
        }
    }

    private Map<String, Object> view(Map<String, Object> row) {
        Map<String, Object> m = new LinkedHashMap<>();
        long id = ((Number) row.get("id")).longValue();
        String contentType = row.get("contentType") == null ? "application/octet-stream" : String.valueOf(row.get("contentType"));
        m.put("id", id);
        m.put("fileName", row.get("fileName"));
        m.put("contentType", contentType);
        m.put("sizeBytes", ((Number) row.get("sizeBytes")).longValue());
        m.put("kind", kindOf(contentType));
        m.put("url", "/api/model/chat/files/" + id);
        return m;
    }

    private static String kindOf(String contentType) {
        return contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("image/") ? "image" : "file";
    }

    private static Long bizId(Map<String, Object> row) {
        Object value = row == null ? null : row.get("bizId");
        return value instanceof Number ? ((Number) value).longValue() : null;
    }

    private static String sanitizeFileName(String raw) {
        String name = StringUtils.hasText(raw) ? raw : "file";
        name = name.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) name = name.substring(slash + 1);
        name = name.replaceAll("[\\p{Cntrl}]", "").trim();
        if (!StringUtils.hasText(name)) name = "file";
        if (name.length() > 255) name = name.substring(name.length() - 255);
        return name;
    }

    private static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) return "";
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static void validateMagic(String ext, byte[] bytes) {
        boolean ok;
        switch (ext) {
            case "png" -> ok = bytes.length >= 8
                    && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47
                    && bytes[4] == 0x0D && bytes[5] == 0x0A && bytes[6] == 0x1A && bytes[7] == 0x0A;
            case "jpg", "jpeg" -> ok = bytes.length >= 3
                    && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF;
            case "gif" -> ok = bytes.length >= 6
                    && bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F'
                    && bytes[3] == '8' && (bytes[4] == '7' || bytes[4] == '9') && bytes[5] == 'a';
            case "webp" -> ok = bytes.length >= 12
                    && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
            case "pdf" -> ok = bytes.length >= 5
                    && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-';
            default -> ok = true;
        }
        if (!ok) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文件内容与扩展名不一致");
        }
    }
}
