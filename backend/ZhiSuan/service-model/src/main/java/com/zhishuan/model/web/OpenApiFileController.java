package com.zhishuan.model.web;

import com.zhishuan.common.result.Result;
import com.zhishuan.model.service.OpenApiFileService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 开放 API 文档上传（zs-Key）：不落平台库，按 model 直推上游 Files，返回上游 file_id。
 * 鉴权由 ApiKey 拦截器完成。
 */
@RestController
@RequestMapping("/api/model/v1")
public class OpenApiFileController {

    private final OpenApiFileService openApiFileService;

    public OpenApiFileController(OpenApiFileService openApiFileService) {
        this.openApiFileService = openApiFileService;
    }

    @PostMapping(value = "/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Map<String, Object>> upload(
            @RequestParam("model") String model,
            @RequestParam("file") MultipartFile file) {
        return Result.ok(openApiFileService.uploadToUpstream(model, file));
    }
}
