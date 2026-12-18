package com.zhishuan.model.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.config.StorageProperties;
import com.zhishuan.model.repo.ChannelKeyRepository;
import com.zhishuan.model.repo.ChannelRepository;
import com.zhishuan.model.repo.ContractRepository;
import com.zhishuan.model.repo.FileRepository;
import com.zhishuan.model.repo.ProviderRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SupplyAdminService {

    private final ProviderRepository providerRepository;
    private final ContractRepository contractRepository;
    private final FileRepository fileRepository;
    private final ChannelRepository channelRepository;
    private final ChannelKeyRepository channelKeyRepository;
    private final StorageProperties storageProperties;

    public SupplyAdminService(ProviderRepository providerRepository,
                              ContractRepository contractRepository,
                              FileRepository fileRepository,
                              ChannelRepository channelRepository,
                              ChannelKeyRepository channelKeyRepository,
                              StorageProperties storageProperties) {
        this.providerRepository = providerRepository;
        this.contractRepository = contractRepository;
        this.fileRepository = fileRepository;
        this.channelRepository = channelRepository;
        this.channelKeyRepository = channelKeyRepository;
        this.storageProperties = storageProperties;
    }

    // ---------- provider ----------

    public List<Map<String, Object>> listProviders(Integer status) {
        return providerRepository.list(status);
    }

    public Map<String, Object> getProvider(long id) {
        Map<String, Object> row = providerRepository.findById(id);
        if (row == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "厂商不存在");
        }
        return row;
    }

    public Map<String, Object> createProvider(String name, String shortName, String logoUrl, String contact, String remark, Integer status) {
        requireText(name, "厂商名称不能为空");
        int st = status == null ? 1 : status;
        long id = providerRepository.insert(name.trim(), emptyToNull(shortName), emptyToNull(logoUrl),
                emptyToNull(contact), emptyToNull(remark), st);
        return getProvider(id);
    }

    public Map<String, Object> updateProvider(long id, String name, String shortName, String logoUrl,
                                              String contact, String remark, Integer status) {
        getProvider(id);
        requireText(name, "厂商名称不能为空");
        int st = status == null ? 1 : status;
        providerRepository.update(id, name.trim(), emptyToNull(shortName), emptyToNull(logoUrl),
                emptyToNull(contact), emptyToNull(remark), st);
        return getProvider(id);
    }

    public Map<String, Object> setProviderStatus(long id, int status) {
        getProvider(id);
        providerRepository.updateStatus(id, status);
        return getProvider(id);
    }

    // ---------- contract ----------

    public List<Map<String, Object>> listContracts(Long providerId) {
        return contractRepository.listByProvider(providerId);
    }

    public Map<String, Object> getContract(long id) {
        Map<String, Object> row = contractRepository.findById(id);
        if (row == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "合同不存在");
        }
        return row;
    }

    public Map<String, Object> createContract(long providerId, String title, String versionNo,
                                              long costIn, long costOut, Long fileId,
                                              LocalDateTime startAt, LocalDateTime endAt, Integer status) {
        if (!providerRepository.exists(providerId)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "厂商不存在");
        }
        requireText(title, "合同标题不能为空");
        requireText(versionNo, "版本号不能为空");
        if (costIn < 0 || costOut < 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "采购价不能为负");
        }
        if (fileId != null && fileRepository.findById(fileId) == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "合同文件不存在");
        }
        int st = status == null ? 1 : status;
        long id = contractRepository.insert(providerId, title.trim(), versionNo.trim(), costIn, costOut,
                fileId, startAt, endAt, st);
        if (fileId != null) {
            fileRepository.updateBizId(fileId, id);
        }
        return getContract(id);
    }

    public Map<String, Object> updateContract(long id, String title, String versionNo,
                                              long costIn, long costOut, Long fileId,
                                              LocalDateTime startAt, LocalDateTime endAt, Integer status) {
        getContract(id);
        requireText(title, "合同标题不能为空");
        requireText(versionNo, "版本号不能为空");
        if (costIn < 0 || costOut < 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "采购价不能为负");
        }
        if (fileId != null && fileRepository.findById(fileId) == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "合同文件不存在");
        }
        int st = status == null ? 1 : status;
        contractRepository.update(id, title.trim(), versionNo.trim(), costIn, costOut, fileId, startAt, endAt, st);
        if (fileId != null) {
            fileRepository.updateBizId(fileId, id);
        }
        return getContract(id);
    }

    public Map<String, Object> setContractStatus(long id, int status) {
        getContract(id);
        contractRepository.updateStatus(id, status);
        return getContract(id);
    }

    // ---------- file ----------

    public Map<String, Object> uploadContractFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请上传文件");
        }
        String original = file.getOriginalFilename();
        if (!StringUtils.hasText(original)) {
            original = "contract.bin";
        }
        try {
            Path dir = Paths.get(storageProperties.getLocalDir()).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            String stored = UUID.randomUUID().toString().replace("-", "") + "_" + original.replaceAll("[\\\\/]+", "_");
            Path target = dir.resolve(stored);
            byte[] bytes = file.getBytes();
            Files.write(target, bytes);
            String sha = sha256Hex(bytes);
            long id = fileRepository.insert(
                    "CONTRACT",
                    null,
                    original,
                    file.getContentType(),
                    bytes.length,
                    "LOCAL",
                    null,
                    target.toString(),
                    sha
            );
            return fileRepository.findById(id);
        } catch (IOException ex) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "文件保存失败");
        }
    }

    public Map<String, Object> getFile(long id) {
        Map<String, Object> row = fileRepository.findById(id);
        if (row == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文件不存在");
        }
        return row;
    }

    // ---------- channel ----------

    public List<Map<String, Object>> listChannels(Long providerId) {
        return channelRepository.list(providerId);
    }

    public Map<String, Object> getChannel(long id) {
        Map<String, Object> row = channelRepository.findById(id);
        if (row == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "渠道不存在");
        }
        return row;
    }

    public Map<String, Object> createChannel(long providerId, String name, String baseUrl,
                                             String protocol, Integer priority, Integer status) {
        if (!providerRepository.exists(providerId)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "厂商不存在");
        }
        requireText(name, "渠道名称不能为空");
        requireText(baseUrl, "baseUrl 不能为空");
        String proto = StringUtils.hasText(protocol) ? protocol.trim() : "openai";
        int pri = priority == null ? 0 : priority;
        int st = status == null ? 1 : status;
        long id = channelRepository.insert(providerId, name.trim(), baseUrl.trim(), proto, pri, st);
        return getChannel(id);
    }

    public Map<String, Object> updateChannel(long id, String name, String baseUrl,
                                             String protocol, Integer priority, Integer status) {
        getChannel(id);
        requireText(name, "渠道名称不能为空");
        requireText(baseUrl, "baseUrl 不能为空");
        String proto = StringUtils.hasText(protocol) ? protocol.trim() : "openai";
        int pri = priority == null ? 0 : priority;
        int st = status == null ? 1 : status;
        channelRepository.update(id, name.trim(), baseUrl.trim(), proto, pri, st);
        return getChannel(id);
    }

    public Map<String, Object> setChannelStatus(long id, int status) {
        getChannel(id);
        channelRepository.updateStatus(id, status);
        return getChannel(id);
    }

    // ---------- channel key ----------

    public List<Map<String, Object>> listChannelKeys(long channelId) {
        if (!channelRepository.exists(channelId)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "渠道不存在");
        }
        return channelKeyRepository.listByChannel(channelId);
    }

    public Map<String, Object> createChannelKey(long channelId, String apiKey, Integer status) {
        if (!channelRepository.exists(channelId)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "渠道不存在");
        }
        requireText(apiKey, "上游 Key 不能为空");
        String raw = apiKey.trim();
        int st = status == null ? 1 : status;
        String mask = maskKey(raw);
        long id = channelKeyRepository.insert(channelId, raw, mask, st);
        Map<String, Object> row = channelKeyRepository.findById(id);
        // 明文仅创建时返回一次
        row.put("apiKey", raw);
        return row;
    }

    public Map<String, Object> setChannelKeyStatus(long id, int status) {
        Map<String, Object> row = channelKeyRepository.findById(id);
        if (row == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "上游 Key 不存在");
        }
        channelKeyRepository.updateStatus(id, status);
        return channelKeyRepository.findById(id);
    }

    private static void requireText(String v, String msg) {
        if (!StringUtils.hasText(v)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, msg);
        }
    }

    private static String emptyToNull(String v) {
        return StringUtils.hasText(v) ? v.trim() : null;
    }

    private static String maskKey(String key) {
        if (key.length() <= 8) {
            return "****";
        }
        return key.substring(0, 4) + "****" + key.substring(key.length() - 4);
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (Exception ex) {
            return null;
        }
    }
}
