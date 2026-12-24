package com.zhishuan.model.support;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Base64;
import java.util.Locale;

/**
 * logoUrl 入参校验与归一化。
 *
 * <p>允许：
 * <ul>
 *   <li>null / 空串（归一化为 null）</li>
 *   <li>http / https 图片地址</li>
 *   <li>image/png、image/jpeg（含 image/jpg）、image/webp 的 base64 data URL</li>
 * </ul>
 * data URL 整段（含前缀）不超过 {@link #MAX_DATA_URL_CHARS} 字符，必须使用 base64，
 * base64 可解码且解码后的文件魔数与声明类型一致。SVG、GIF、非法 base64、损坏魔数均拒绝。
 * 校验只 trim 整段首尾空白，不截断、不改写 base64 正文。
 */
public final class LogoUrlValidator {

    /** 整段 data URL（含 data: 前缀）允许的最大字符数：200KB 字符。 */
    public static final int MAX_DATA_URL_CHARS = 200 * 1024;

    private static final byte[] PNG_MAGIC = {
            (byte) 0x89, (byte) 0x50, (byte) 0x4E, (byte) 0x47,
            (byte) 0x0D, (byte) 0x0A, (byte) 0x1A, (byte) 0x0A
    };
    private static final byte[] JPEG_MAGIC = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] WEBP_RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] WEBP_TAG = {'W', 'E', 'B', 'P'};

    private enum ImageKind {PNG, JPEG, WEBP}

    private LogoUrlValidator() {
    }

    /**
     * 校验并归一化 logoUrl。null、空串或纯空白返回 null；其余返回 trim 后的原值。
     * 校验失败抛 {@link ResultCode#PARAM_ERROR}。
     */
    public static String normalizeAndValidate(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.regionMatches(true, 0, "data:", 0, 5)) {
            validateDataUrl(value);
            return value;
        }
        validateHttpUrl(value);
        return value;
    }

    private static void validateHttpUrl(String value) {
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException ex) {
            throw invalid("logoUrl 地址格式不正确，请填写 http(s) 图片地址或 PNG/JPEG/WebP 的 base64 data URL");
        }
        String scheme = uri.getScheme();
        if (scheme == null || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
            throw invalid("logoUrl 仅支持 http(s) 图片地址或 PNG/JPEG/WebP 的 base64 data URL");
        }
        String authority = uri.getRawAuthority();
        if (!uri.isAbsolute() || authority == null || authority.isBlank()) {
            throw invalid("logoUrl 地址格式不正确，缺少主机地址");
        }
    }

    private static void validateDataUrl(String value) {
        if (value.length() > MAX_DATA_URL_CHARS) {
            throw invalid("logoUrl data URL 长度不能超过 200KB（" + MAX_DATA_URL_CHARS + " 字符），请压缩图片后重新上传");
        }
        int comma = value.indexOf(',');
        if (comma < 0) {
            throw invalid("logoUrl data URL 格式不正确，缺少数据分隔逗号");
        }
        String header = value.substring(5, comma);
        String payload = value.substring(comma + 1).trim();
        String[] parts = header.split(";");
        String mediaType = parts[0].trim().toLowerCase(Locale.ROOT);
        ImageKind kind;
        switch (mediaType) {
            case "image/png":
                kind = ImageKind.PNG;
                break;
            case "image/jpeg":
            case "image/jpg":
                kind = ImageKind.JPEG;
                break;
            case "image/webp":
                kind = ImageKind.WEBP;
                break;
            default:
                throw invalid("logoUrl 图片仅支持 PNG、JPEG、WebP（不接受 SVG/GIF 等其他格式）");
        }
        if (parts.length < 2 || !"base64".equalsIgnoreCase(parts[parts.length - 1].trim())) {
            throw invalid("logoUrl data URL 必须使用 base64 编码");
        }
        if (payload.isEmpty()) {
            throw invalid("logoUrl 图片内容为空，请重新选择图片");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(payload);
        } catch (IllegalArgumentException ex) {
            throw invalid("logoUrl 图片 base64 解码失败，请重新选择图片");
        }
        if (bytes.length == 0) {
            throw invalid("logoUrl 图片内容为空，请重新选择图片");
        }
        if (!matchesMagic(kind, bytes)) {
            throw invalid("logoUrl 图片内容与声明的格式不一致或文件已损坏");
        }
    }

    private static boolean matchesMagic(ImageKind kind, byte[] bytes) {
        switch (kind) {
            case PNG:
                return startsWith(bytes, PNG_MAGIC);
            case JPEG:
                return startsWith(bytes, JPEG_MAGIC);
            case WEBP:
                return bytes.length >= 12
                        && startsWith(bytes, WEBP_RIFF)
                        && matchesAt(bytes, 8, WEBP_TAG);
            default:
                return false;
        }
    }

    private static boolean startsWith(byte[] bytes, byte[] prefix) {
        return matchesAt(bytes, 0, prefix);
    }

    private static boolean matchesAt(byte[] bytes, int offset, byte[] expected) {
        if (bytes.length < offset + expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if (bytes[offset + i] != expected[i]) {
                return false;
            }
        }
        return true;
    }

    private static BusinessException invalid(String message) {
        return new BusinessException(ResultCode.PARAM_ERROR, message);
    }
}
