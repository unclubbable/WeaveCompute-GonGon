package com.zhishuan.model.web;

import com.zhishuan.common.result.Result;
import com.zhishuan.model.service.SupplyAdminService;
import com.zhishuan.model.web.dto.ChannelKeyCreateRequest;
import com.zhishuan.model.web.dto.ChannelSaveRequest;
import com.zhishuan.model.web.dto.ContractSaveRequest;
import com.zhishuan.model.web.dto.ProviderSaveRequest;
import com.zhishuan.model.web.dto.StatusRequest;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/model/admin")
public class AdminSupplyController {

    private final SupplyAdminService supplyAdminService;

    public AdminSupplyController(SupplyAdminService supplyAdminService) {
        this.supplyAdminService = supplyAdminService;
    }

    @GetMapping("/providers")
    public Result<List<Map<String, Object>>> listProviders(@RequestParam(required = false) Integer status) {
        return Result.ok(supplyAdminService.listProviders(status));
    }

    @GetMapping("/providers/{id}")
    public Result<Map<String, Object>> getProvider(@PathVariable long id) {
        return Result.ok(supplyAdminService.getProvider(id));
    }

    @PostMapping("/providers")
    public Result<Map<String, Object>> createProvider(@Validated @RequestBody ProviderSaveRequest req) {
        return Result.ok(supplyAdminService.createProvider(
                req.getName(), req.getShortName(), req.getLogoUrl(), req.getContact(), req.getRemark(), req.getStatus()
        ));
    }

    @PutMapping("/providers/{id}")
    public Result<Map<String, Object>> updateProvider(@PathVariable long id,
                                                      @Validated @RequestBody ProviderSaveRequest req) {
        return Result.ok(supplyAdminService.updateProvider(
                id, req.getName(), req.getShortName(), req.getLogoUrl(), req.getContact(), req.getRemark(), req.getStatus()
        ));
    }

    @PutMapping("/providers/{id}/status")
    public Result<Map<String, Object>> providerStatus(@PathVariable long id,
                                                      @Validated @RequestBody StatusRequest req) {
        return Result.ok(supplyAdminService.setProviderStatus(id, req.getStatus()));
    }

    @GetMapping("/contracts")
    public Result<List<Map<String, Object>>> listContracts(@RequestParam(required = false) Long providerId) {
        return Result.ok(supplyAdminService.listContracts(providerId));
    }

    @GetMapping("/contracts/{id}")
    public Result<Map<String, Object>> getContract(@PathVariable long id) {
        return Result.ok(supplyAdminService.getContract(id));
    }

    @PostMapping("/contracts")
    public Result<Map<String, Object>> createContract(@Validated @RequestBody ContractSaveRequest req) {
        return Result.ok(supplyAdminService.createContract(
                req.getProviderId(), req.getTitle(), req.getVersionNo(),
                req.getCostIn(), req.getCostOut(), req.getFileId(),
                req.getStartAt(), req.getEndAt(), req.getStatus()
        ));
    }

    @PutMapping("/contracts/{id}")
    public Result<Map<String, Object>> updateContract(@PathVariable long id,
                                                      @Validated @RequestBody ContractSaveRequest req) {
        return Result.ok(supplyAdminService.updateContract(
                id, req.getTitle(), req.getVersionNo(),
                req.getCostIn(), req.getCostOut(), req.getFileId(),
                req.getStartAt(), req.getEndAt(), req.getStatus()
        ));
    }

    @PutMapping("/contracts/{id}/status")
    public Result<Map<String, Object>> contractStatus(@PathVariable long id,
                                                      @Validated @RequestBody StatusRequest req) {
        return Result.ok(supplyAdminService.setContractStatus(id, req.getStatus()));
    }

    @PostMapping("/files/contract")
    public Result<Map<String, Object>> uploadContractFile(@RequestParam("file") MultipartFile file) {
        return Result.ok(supplyAdminService.uploadContractFile(file));
    }

    @GetMapping("/files/{id}")
    public Result<Map<String, Object>> getFile(@PathVariable long id) {
        return Result.ok(supplyAdminService.getFile(id));
    }

    @GetMapping("/files/{id}/download")
    public org.springframework.http.ResponseEntity<org.springframework.core.io.Resource> downloadFile(
            @PathVariable long id) {
        Map<String, Object> meta = supplyAdminService.getFile(id);
        org.springframework.core.io.Resource body = supplyAdminService.loadFileContent(id);
        String fileName = String.valueOf(meta.get("fileName"));
        String contentType = meta.get("contentType") == null
                ? "application/octet-stream"
                : String.valueOf(meta.get("contentType"));
        return org.springframework.http.ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + fileName.replace("\"", "") + "\"")
                .contentType(org.springframework.http.MediaType.parseMediaType(contentType))
                .body(body);
    }

    @GetMapping("/channels")
    public Result<List<Map<String, Object>>> listChannels(@RequestParam(required = false) Long providerId) {
        return Result.ok(supplyAdminService.listChannels(providerId));
    }

    @GetMapping("/channels/{id}")
    public Result<Map<String, Object>> getChannel(@PathVariable long id) {
        return Result.ok(supplyAdminService.getChannel(id));
    }

    @PostMapping("/channels")
    public Result<Map<String, Object>> createChannel(@Validated @RequestBody ChannelSaveRequest req) {
        return Result.ok(supplyAdminService.createChannel(
                req.getProviderId(), req.getName(), req.getBaseUrl(),
                req.getProtocol(), req.getPriority(), req.getRemark(), req.getStatus()
        ));
    }

    @PutMapping("/channels/{id}")
    public Result<Map<String, Object>> updateChannel(@PathVariable long id,
                                                     @Validated @RequestBody ChannelSaveRequest req) {
        return Result.ok(supplyAdminService.updateChannel(
                id, req.getName(), req.getBaseUrl(), req.getProtocol(),
                req.getPriority(), req.getRemark(), req.getStatus()
        ));
    }

    @PutMapping("/channels/{id}/status")
    public Result<Map<String, Object>> channelStatus(@PathVariable long id,
                                                     @Validated @RequestBody StatusRequest req) {
        return Result.ok(supplyAdminService.setChannelStatus(id, req.getStatus()));
    }

    @GetMapping("/channel-keys")
    public Result<List<Map<String, Object>>> listKeys(@RequestParam long channelId) {
        return Result.ok(supplyAdminService.listChannelKeys(channelId));
    }

    @PostMapping("/channel-keys")
    public Result<Map<String, Object>> createKey(@Validated @RequestBody ChannelKeyCreateRequest req) {
        return Result.ok(supplyAdminService.createChannelKey(req.getChannelId(), req.getApiKey(), req.getStatus()));
    }

    @PutMapping("/channel-keys/{id}/status")
    public Result<Map<String, Object>> keyStatus(@PathVariable long id,
                                                 @Validated @RequestBody StatusRequest req) {
        return Result.ok(supplyAdminService.setChannelKeyStatus(id, req.getStatus()));
    }
}
