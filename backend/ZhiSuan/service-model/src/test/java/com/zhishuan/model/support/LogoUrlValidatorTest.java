package com.zhishuan.model.support;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogoUrlValidatorTest {

    // 由 Pillow 生成的最小合法图片样本（1x1 RGB），用于覆盖 PNG / JPEG / WebP 三种文件魔数。
    private static final String PNG_BASE64 =
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGNQTX4NAAIkAXSaGkHUAAAAAElFTkSuQmCC";
    private static final String JPEG_BASE64 =
            "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAYEBQYFBAYGBQYHBwYIChAKCgkJChQODwwQFxQYGBcUFhYaHSUfGhsjHBYWICwgIyYnKSopGR8tMC0oMCUoKSj/2wBDAQcHBwoIChMKChMoGhYaKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCj/wAARCAABAAEDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDlKKKK/WT48//Z";
    private static final String WEBP_BASE64 = "UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQsZZ0vf+BiOh/AAA=";
    private static final String PNG_DATA_URL = "data:image/png;base64," + PNG_BASE64;
    private static final String JPEG_DATA_URL = "data:image/jpeg;base64," + JPEG_BASE64;
    private static final String WEBP_DATA_URL = "data:image/webp;base64," + WEBP_BASE64;

    @Test
    void allowsNullEmptyAndBlank() {
        assertNull(LogoUrlValidator.normalizeAndValidate(null));
        assertNull(LogoUrlValidator.normalizeAndValidate(""));
        assertNull(LogoUrlValidator.normalizeAndValidate("   \n\t "));
    }

    @Test
    void acceptsHttpAndHttpsUrls() {
        assertEquals("https://cdn.example.com/logo.png?v=2",
                LogoUrlValidator.normalizeAndValidate("  https://cdn.example.com/logo.png?v=2  "));
        assertEquals("http://127.0.0.1:8080/logo.png",
                LogoUrlValidator.normalizeAndValidate("http://127.0.0.1:8080/logo.png"));
        assertEquals("HTTPS://example.com/a.webp",
                LogoUrlValidator.normalizeAndValidate("HTTPS://example.com/a.webp"));
    }

    @Test
    void acceptsPngJpegAndWebpDataUrls() {
        assertEquals(PNG_DATA_URL, LogoUrlValidator.normalizeAndValidate(PNG_DATA_URL));
        assertEquals(JPEG_DATA_URL, LogoUrlValidator.normalizeAndValidate(JPEG_DATA_URL));
        assertEquals(WEBP_DATA_URL, LogoUrlValidator.normalizeAndValidate(WEBP_DATA_URL));
        assertEquals("data:image/jpg;base64," + JPEG_BASE64,
                LogoUrlValidator.normalizeAndValidate("data:image/jpg;base64," + JPEG_BASE64));
        String upper = "DATA:IMAGE/PNG;BASE64," + PNG_BASE64;
        assertEquals(upper, LogoUrlValidator.normalizeAndValidate(upper));
    }

    @Test
    void acceptsDataUrlWithParametersAndOuterWhitespace() {
        String withParams = "data:image/png;charset=utf-8;base64," + PNG_BASE64;
        assertEquals(withParams, LogoUrlValidator.normalizeAndValidate("  " + withParams + "\n"));
    }

    @Test
    void rejectsSvgEvenIfBase64IsValid() {
        String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"1\" height=\"1\"/></svg>";
        String svgUrl = "data:image/svg+xml;base64,"
                + Base64.getEncoder().encodeToString(svg.getBytes(StandardCharsets.UTF_8));
        assertInvalid(svgUrl, "仅支持 PNG、JPEG、WebP");
        assertInvalid("data:image/svg+xml;charset=utf-8," + svg, "仅支持 PNG、JPEG、WebP");
    }

    @Test
    void rejectsGifAndOtherImageTypes() {
        String gif = "R0lGODlhAQABAIAAAAAAAP///ywAAAAAAQABAAACAUwAOw==";
        assertInvalid("data:image/gif;base64," + gif, "仅支持 PNG、JPEG、WebP");
        assertInvalid("data:text/plain;base64," + PNG_BASE64, "仅支持 PNG、JPEG、WebP");
    }

    @Test
    void rejectsInvalidBase64() {
        assertInvalid("data:image/png;base64,@@@@not-base64@@@@", "base64 解码失败");
        assertInvalid("data:image/png;base64,A", "base64 解码失败");
    }

    @Test
    void rejectsWrongMagicForDeclaredType() {
        assertInvalid("data:image/png;base64," + JPEG_BASE64, "格式不一致或文件已损坏");
        assertInvalid("data:image/jpeg;base64," + PNG_BASE64, "格式不一致或文件已损坏");
        assertInvalid("data:image/webp;base64," + PNG_BASE64, "格式不一致或文件已损坏");
        assertInvalid("data:image/png;base64,AAAA", "格式不一致或文件已损坏");
    }

    @Test
    void rejectsOversizedDataUrlWithoutTruncating() {
        String oversize = PNG_DATA_URL + "A".repeat(LogoUrlValidator.MAX_DATA_URL_CHARS);
        assertTrue(oversize.length() > LogoUrlValidator.MAX_DATA_URL_CHARS);
        assertInvalid(oversize, "200KB");
        assertInvalid("data:image/png;base64," + "A".repeat(LogoUrlValidator.MAX_DATA_URL_CHARS) + "AAAA", "200KB");
    }

    @Test
    void rejectsDataUrlWithoutBase64MarkerAndMissingParts() {
        assertInvalid("data:image/png," + PNG_BASE64, "必须使用 base64");
        assertInvalid("data:image/png;base64", "缺少数据分隔逗号");
        assertInvalid("data:image/png;base64,", "内容为空");
        assertInvalid("data:image/png;base64,   ", "内容为空");
    }

    @Test
    void rejectsNonHttpSchemesAndMalformedUrls() {
        assertInvalid("ftp://example.com/logo.png", "仅支持 http(s)");
        assertInvalid("file:///C:/logo.png", "仅支持 http(s)");
        assertInvalid("javascript:alert(1)", "仅支持 http(s)");
        assertInvalid("https://", "logoUrl");
        assertInvalid("https://exa mple.com/logo.png", "logoUrl");
        assertInvalid("//example.com/logo.png", "logoUrl");
        assertInvalid("not a url", "logoUrl");
        assertInvalid("data:image/png;base64, truncated-without-padding", "logoUrl");
    }

    private static void assertInvalid(String value, String expectedMessagePart) {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> LogoUrlValidator.normalizeAndValidate(value));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), ex.getCode());
        assertTrue(ex.getMessage() != null && ex.getMessage().contains(expectedMessagePart),
                "expected message containing [" + expectedMessagePart + "] but was: " + ex.getMessage());
    }
}
