package com.zhishuan.model.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 上游文档 Files API：先上传拿 file_id，再给 chat 引用（DeepSeek 等文档协议）。
 */
@Service
public class UpstreamDocumentService {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public UpstreamDocumentService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(15))
                // 避免继承系统 HTTP(S)_PROXY，导致大文件 multipart 被中间层 500
                .proxy(HttpClient.Builder.NO_PROXY)
                .build();
    }

    /**
     * Upload a document to upstream {@code POST /files}.
     *
     * @return upstream file id (e.g. file-api-xxxx)
     */
    public String upload(String channelBaseUrl, String apiKey, String filename,
                         String contentType, byte[] bytes) {
        if (!StringUtils.hasText(channelBaseUrl)) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "渠道 Base URL 未配置");
        }
        if (!StringUtils.hasText(apiKey)) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "渠道无可用上游 Key");
        }
        if (bytes == null || bytes.length == 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文件内容为空");
        }
        String name = StringUtils.hasText(filename) ? filename : "file.bin";
        String purpose = purposeFor(name, contentType);
        String mime = StringUtils.hasText(contentType) ? contentType.trim() : "application/octet-stream";
        // 上游 multipart 的 filename 用稳定 ASCII，避免非 ASCII / 特殊字符触发上游 500 或挂死
        String uploadName = asciiFilename(name);
        if (!uploadName.contains(".")) {
            uploadName = uploadName + extensionFor(name, mime);
        }
        String url = filesEndpoint(channelBaseUrl);

        String boundary = "----zsfiles" + UUID.randomUUID().toString().replace("-", "");
        byte[] body;
        try {
            body = buildMultipart(boundary, purpose, uploadName, mime, bytes);
        } catch (IOException ex) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "上游文件上传组包失败");
        }

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(180))
                .header("Authorization", "Bearer " + apiKey.trim())
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();

        HttpResponse<String> resp;
        try {
            resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "上游文件上传被中断");
        } catch (IOException ex) {
            String detail = ex.getMessage();
            if (StringUtils.hasText(detail) && detail.length() > 160) {
                detail = detail.substring(0, 160) + "…";
            }
            throw new BusinessException(ResultCode.BUSINESS_ERROR,
                    StringUtils.hasText(detail) ? ("上游文件上传不可用：" + detail) : "上游文件上传不可用");
        }

        if (resp.statusCode() < 200 || resp.statusCode() >= 300 || !StringUtils.hasText(resp.body())) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, upstreamUploadErrorMessage(resp.statusCode(), resp.body()));
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> parsed = objectMapper.readValue(resp.body(), Map.class);
            Object id = parsed.get("id");
            if (id == null || !StringUtils.hasText(String.valueOf(id))) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "上游未返回 file_id");
            }
            return String.valueOf(id).trim();
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "上游文件上传响应解析失败");
        }
    }

    /**
     * DeepSeek：purpose 字段必须出现在 file 字段之前。
     * Content-Disposition 的 filename 只用 ASCII，避免上游对非 ASCII 头解析失败。
     */
    private static byte[] buildMultipart(String boundary, String purpose, String filename,
                                         String mime, byte[] fileBytes) throws IOException {
        String safeName = asciiFilename(filename);
        ByteArrayOutputStream out = new ByteArrayOutputStream(fileBytes.length + 512);
        String preamble = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"purpose\"\r\n\r\n"
                + purpose + "\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + safeName + "\"\r\n"
                + "Content-Type: " + mime + "\r\n\r\n";
        out.write(preamble.getBytes(StandardCharsets.US_ASCII));
        out.write(fileBytes);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.US_ASCII));
        return out.toByteArray();
    }

    static String asciiFilename(String filename) {
        String name = StringUtils.hasText(filename) ? filename : "file.bin";
        name = name.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) name = name.substring(slash + 1);
        String ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0 && dot < name.length() - 1) {
            ext = name.substring(dot + 1).replaceAll("[^A-Za-z0-9]", "").toLowerCase(Locale.ROOT);
            name = name.substring(0, dot);
        }
        StringBuilder sb = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            // 排除 + 等易被中间层改写的符号，只留安全子集
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '-' || c == '_' || c == '.') {
                sb.append(c);
            }
        }
        String stem = sb.toString().replaceAll("[._]+", "_").replaceAll("^_|_$", "");
        if (!StringUtils.hasText(stem)) {
            stem = "file";
        }
        if (stem.length() > 80) {
            stem = stem.substring(0, 80);
        }
        if (StringUtils.hasText(ext)) {
            return stem + "." + ext;
        }
        return stem;
    }

    private static String extensionFor(String filename, String contentType) {
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        String ct = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        if (ct.contains("pdf") || name.endsWith(".pdf")) return ".pdf";
        if (name.endsWith(".docx") || ct.contains("wordprocessingml")) return ".docx";
        if (name.endsWith(".doc") || ct.contains("msword")) return ".doc";
        if (name.endsWith(".pptx") || ct.contains("presentationml")) return ".pptx";
        if (name.endsWith(".xlsx") || ct.contains("spreadsheetml")) return ".xlsx";
        if (name.endsWith(".txt") || ct.startsWith("text/plain")) return ".txt";
        if (name.endsWith(".md") || ct.contains("markdown")) return ".md";
        if (name.endsWith(".csv") || ct.contains("csv")) return ".csv";
        if (name.endsWith(".json") || ct.contains("json")) return ".json";
        return ".bin";
    }

    private String upstreamUploadErrorMessage(int status, String body) {
        if (StringUtils.hasText(body)) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> parsed = objectMapper.readValue(body, Map.class);
                Object err = parsed.get("error");
                if (err instanceof Map) {
                    Object msg = ((Map<?, ?>) err).get("message");
                    if (msg != null && StringUtils.hasText(String.valueOf(msg))) {
                        String m = String.valueOf(msg).trim();
                        if (m.length() > 200) m = m.substring(0, 200) + "…";
                        return "上游文件上传失败：" + m;
                    }
                }
                Object msg = parsed.get("msg");
                if (msg != null && StringUtils.hasText(String.valueOf(msg))) {
                    return "上游文件上传失败：" + String.valueOf(msg).trim();
                }
            } catch (Exception ignore) {
                // fall through
            }
        }
        return "上游文件上传失败（HTTP " + status + "）";
    }

    public static boolean isUpstreamFileId(String fileId) {
        if (!StringUtils.hasText(fileId)) return false;
        String id = fileId.trim();
        return id.startsWith("file-api-") || id.startsWith("file-");
    }

    public static boolean looksLikePlatformFileId(String fileId) {
        if (!StringUtils.hasText(fileId)) return false;
        String id = fileId.trim();
        if (isUpstreamFileId(id)) return false;
        try {
            long n = Long.parseLong(id);
            return n > 0;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    public static boolean isImageContentType(String contentType) {
        return contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("image/");
    }

    public static boolean isDocumentFilenameOrType(String filename, String contentType) {
        if (isImageContentType(contentType)) return false;
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        String ct = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        if (ct.contains("pdf") || name.endsWith(".pdf")) return true;
        if (ct.contains("word") || ct.contains("officedocument") || ct.contains("msword")
                || ct.contains("powerpoint") || ct.contains("excel")
                || name.endsWith(".doc") || name.endsWith(".docx")
                || name.endsWith(".ppt") || name.endsWith(".pptx")
                || name.endsWith(".xls") || name.endsWith(".xlsx")) {
            return true;
        }
        // 文本类也走 Files API（DeepSeek user_data）
        if (ct.startsWith("text/") || ct.contains("json") || ct.contains("xml")
                || name.endsWith(".txt") || name.endsWith(".md") || name.endsWith(".csv")
                || name.endsWith(".json") || name.endsWith(".xml") || name.endsWith(".yaml")
                || name.endsWith(".yml") || name.endsWith(".log") || name.endsWith(".rtf")) {
            return true;
        }
        // 未知非图片的 file part 一律按文档上传
        return true;
    }

    private static String purposeFor(String filename, String contentType) {
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        String ct = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        if (ct.contains("pdf") || name.endsWith(".pdf")
                || ct.contains("word") || ct.contains("officedocument") || ct.contains("msword")
                || ct.contains("powerpoint")
                || name.endsWith(".doc") || name.endsWith(".docx")
                || name.endsWith(".ppt") || name.endsWith(".pptx")) {
            return "text_recognition";
        }
        return "user_data";
    }

    /** channel baseUrl may be https://api.deepseek.com or .../v1 */
    static String filesEndpoint(String channelBaseUrl) {
        String base = channelBaseUrl.trim().replaceAll("/+$", "");
        if (base.endsWith("/v1")) {
            return base + "/files";
        }
        return base + "/files";
    }
}
