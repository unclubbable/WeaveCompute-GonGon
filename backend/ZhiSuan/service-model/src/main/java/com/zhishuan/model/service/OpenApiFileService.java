package com.zhishuan.model.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.repo.CatalogRepository;
import com.zhishuan.model.repo.ChannelKeyRepository;
import com.zhishuan.model.repo.ChannelRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 开放 API 附件：不写 zs_file，按选定模型直推上游 Files，返回上游 file_id。
 */
@Service
public class OpenApiFileService {

    private final ChatFileService chatFileService;
    private final CatalogRepository catalogRepository;
    private final ChannelRepository channelRepository;
    private final ChannelKeyRepository channelKeyRepository;
    private final UpstreamDocumentService upstreamDocumentService;

    public OpenApiFileService(ChatFileService chatFileService,
                              CatalogRepository catalogRepository,
                              ChannelRepository channelRepository,
                              ChannelKeyRepository channelKeyRepository,
                              UpstreamDocumentService upstreamDocumentService) {
        this.chatFileService = chatFileService;
        this.catalogRepository = catalogRepository;
        this.channelRepository = channelRepository;
        this.channelKeyRepository = channelKeyRepository;
        this.upstreamDocumentService = upstreamDocumentService;
    }

    /**
     * @param modelCode 与后续 chat completions 使用的 model 一致，用于解析渠道
     */
    public Map<String, Object> uploadToUpstream(String modelCode, MultipartFile file) {
        if (!StringUtils.hasText(modelCode)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "model 不能为空（须与后续 chat 使用的模型一致）");
        }
        ChatFileService.AllowedFile allowed = chatFileService.readAllowedFile(file);
        if ("image".equals(allowed.kind())) {
            throw new BusinessException(ResultCode.PARAM_ERROR,
                    "图片请在 chat 的 image_url 中直接传 URL/base64，不要走 /v1/files");
        }

        Map<String, Object> catalog = catalogRepository.findByModelCode(modelCode.trim());
        if (catalog == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "模型不存在");
        }
        if (((Number) catalog.get("status")).intValue() != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "模型未上架");
        }
        Set<String> mods = parseModalities(catalog.get("inputModalities"));
        if (!mods.contains("FILE")) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "当前模型不支持文件输入，请更换模型");
        }

        Long channelId = (Long) catalog.get("channelId");
        if (channelId == null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "模型未绑定渠道");
        }
        Map<String, Object> channel = channelRepository.findById(channelId);
        if (channel == null || ((Number) channel.get("status")).intValue() != 1) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "上游渠道不可用");
        }

        String protocol = channel.get("protocol") == null ? "" : String.valueOf(channel.get("protocol"));
        String baseUrl = channel.get("baseUrl") == null ? "" : String.valueOf(channel.get("baseUrl"));
        boolean mock = "mock".equalsIgnoreCase(protocol)
                || baseUrl.toLowerCase(Locale.ROOT).startsWith("mock://");
        if (mock) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "假桩渠道不支持上游 Files 上传");
        }

        String plainKey = channelKeyRepository.findActivePlainKey(channelId);
        if (!StringUtils.hasText(plainKey)) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "渠道无可用上游 Key");
        }

        String upstreamId = upstreamDocumentService.upload(
                baseUrl, plainKey, allowed.fileName(), allowed.contentType(), allowed.bytes());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", upstreamId);
        out.put("object", "file");
        out.put("fileName", allowed.fileName());
        out.put("contentType", allowed.contentType());
        out.put("bytes", allowed.bytes().length);
        out.put("purpose", purposeHint(allowed.fileName(), allowed.contentType()));
        return out;
    }

    private static String purposeHint(String filename, String contentType) {
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        String ct = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        if (ct.contains("pdf") || name.endsWith(".pdf")
                || name.endsWith(".doc") || name.endsWith(".docx")
                || name.endsWith(".ppt") || name.endsWith(".pptx")) {
            return "text_recognition";
        }
        return "user_data";
    }

    private static Set<String> parseModalities(Object raw) {
        Set<String> mods = new HashSet<>();
        if (raw == null) return mods;
        for (String part : String.valueOf(raw).split(",")) {
            String m = part.trim().toUpperCase(Locale.ROOT);
            if (!m.isEmpty()) mods.add(m);
        }
        return mods;
    }
}
