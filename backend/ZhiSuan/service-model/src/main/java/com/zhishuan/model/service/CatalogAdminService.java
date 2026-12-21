package com.zhishuan.model.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.repo.CatalogRepository;
import com.zhishuan.model.repo.ChannelRepository;
import com.zhishuan.model.repo.ContractRepository;
import com.zhishuan.model.repo.ProviderRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

@Service
public class CatalogAdminService {

    private final CatalogRepository catalogRepository;
    private final ProviderRepository providerRepository;
    private final ContractRepository contractRepository;
    private final ChannelRepository channelRepository;
    private final PlazaCatalogCache plazaCatalogCache;

    public CatalogAdminService(CatalogRepository catalogRepository,
                               ProviderRepository providerRepository,
                               ContractRepository contractRepository,
                               ChannelRepository channelRepository,
                               PlazaCatalogCache plazaCatalogCache) {
        this.catalogRepository = catalogRepository;
        this.providerRepository = providerRepository;
        this.contractRepository = contractRepository;
        this.channelRepository = channelRepository;
        this.plazaCatalogCache = plazaCatalogCache;
    }

    public List<Map<String, Object>> list(Long providerId, Integer status, Integer visibleC, Integer visibleB, Integer hotPick) {
        return catalogRepository.list(providerId, status, visibleC, visibleB, hotPick);
    }

    public Map<String, Object> get(long id) {
        Map<String, Object> row = catalogRepository.findById(id);
        if (row == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "模型不存在");
        }
        return row;
    }

    public Map<String, Object> create(String modelCode, String displayName, String brief, long providerId,
                                      Long contractId, Long channelId, long priceIn, long priceOut,
                                      Long officialPriceIn, Long officialPriceOut, String badgeText,
                                      Integer ctxLength, String paramNote, String logoUrl, String markLetter,
                                      Integer hotPick, Integer visibleC, Integer visibleB, Integer chatEnabled,
                                      Integer status, Integer sortNo) {
        String code = requireCode(modelCode);
        requireText(displayName, "展示名称不能为空");
        if (!providerRepository.exists(providerId)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "厂商不存在");
        }
        if (catalogRepository.existsByModelCode(code, null)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "modelCode 已存在");
        }
        if (priceIn < 0 || priceOut < 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "售价不能为负");
        }
        if ((officialPriceIn != null && officialPriceIn < 0) || (officialPriceOut != null && officialPriceOut < 0)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "官方参考价不能为负");
        }

        int st = status == null ? 0 : status;
        int hot = hotPick == null ? 0 : hotPick;
        int vc = visibleC == null ? 1 : visibleC;
        int vb = visibleB == null ? 1 : visibleB;
        int chat = chatEnabled == null ? 1 : chatEnabled;
        int sort = sortNo == null ? 0 : sortNo;

        validateShelfLinks(st, providerId, contractId, channelId, priceIn, priceOut);

        long id = catalogRepository.insert(
                code, displayName.trim(), emptyToNull(brief), providerId, contractId, channelId,
                priceIn, priceOut, officialPriceIn, officialPriceOut, emptyToNull(badgeText),
                ctxLength, emptyToNull(paramNote), emptyToNull(logoUrl), emptyToNull(markLetter),
                hot, vc, vb, chat, st, sort
        );
        plazaCatalogCache.evict();
        return get(id);
    }

    public Map<String, Object> update(long id, String modelCode, String displayName, String brief, long providerId,
                                      Long contractId, Long channelId, long priceIn, long priceOut,
                                      Long officialPriceIn, Long officialPriceOut, String badgeText,
                                      Integer ctxLength, String paramNote, String logoUrl, String markLetter,
                                      Integer hotPick, Integer visibleC, Integer visibleB, Integer chatEnabled,
                                      Integer status, Integer sortNo) {
        Map<String, Object> existing = get(id);
        String code = requireCode(modelCode);
        requireText(displayName, "展示名称不能为空");
        if (!providerRepository.exists(providerId)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "厂商不存在");
        }
        if (catalogRepository.existsByModelCode(code, id)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "modelCode 已存在");
        }
        if (priceIn < 0 || priceOut < 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "售价不能为负");
        }
        if ((officialPriceIn != null && officialPriceIn < 0) || (officialPriceOut != null && officialPriceOut < 0)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "官方参考价不能为负");
        }

        int st = status == null ? ((Number) existing.get("status")).intValue() : status;
        int hot = hotPick == null ? ((Number) existing.get("hotPick")).intValue() : hotPick;
        int vc = visibleC == null ? ((Number) existing.get("visibleC")).intValue() : visibleC;
        int vb = visibleB == null ? ((Number) existing.get("visibleB")).intValue() : visibleB;
        int chat = chatEnabled == null ? ((Number) existing.get("chatEnabled")).intValue() : chatEnabled;
        int sort = sortNo == null ? ((Number) existing.get("sortNo")).intValue() : sortNo;

        validateShelfLinks(st, providerId, contractId, channelId, priceIn, priceOut);

        catalogRepository.update(
                id, code, displayName.trim(), emptyToNull(brief), providerId, contractId, channelId,
                priceIn, priceOut, officialPriceIn, officialPriceOut, emptyToNull(badgeText),
                ctxLength, emptyToNull(paramNote), emptyToNull(logoUrl), emptyToNull(markLetter),
                hot, vc, vb, chat, st, sort
        );
        plazaCatalogCache.evict();
        return get(id);
    }

    public Map<String, Object> setStatus(long id, int status) {
        Map<String, Object> row = get(id);
        Long contractId = (Long) row.get("contractId");
        Long channelId = (Long) row.get("channelId");
        long providerId = ((Number) row.get("providerId")).longValue();
        long priceIn = ((Number) row.get("priceIn")).longValue();
        long priceOut = ((Number) row.get("priceOut")).longValue();
        validateShelfLinks(status, providerId, contractId, channelId, priceIn, priceOut);
        catalogRepository.updateStatus(id, status);
        plazaCatalogCache.evict();
        return get(id);
    }

    private void validateShelfLinks(int status, long providerId, Long contractId, Long channelId,
                                    long priceIn, long priceOut) {
        if (status != 1) {
            return;
        }
        if (channelId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "上架必须绑定渠道");
        }
        if (contractId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "上架必须绑定合同");
        }
        Map<String, Object> channel = channelRepository.findById(channelId);
        if (channel == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "渠道不存在");
        }
        if (((Number) channel.get("providerId")).longValue() != providerId) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "渠道所属厂商与目录厂商不一致");
        }
        if (((Number) channel.get("status")).intValue() != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "渠道未启用，不能上架");
        }
        Map<String, Object> contract = contractRepository.findById(contractId);
        if (contract == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "合同不存在");
        }
        if (((Number) contract.get("providerId")).longValue() != providerId) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "合同所属厂商与目录厂商不一致");
        }
        if (((Number) contract.get("status")).intValue() != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "合同未生效，不能上架");
        }
        long costIn = ((Number) contract.get("costIn")).longValue();
        long costOut = ((Number) contract.get("costOut")).longValue();
        if (priceIn < costIn || priceOut < costOut) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "上架售价不能低于合同采购价");
        }
    }

    private static String requireCode(String modelCode) {
        if (!StringUtils.hasText(modelCode)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "modelCode 不能为空");
        }
        return modelCode.trim();
    }

    private static void requireText(String v, String msg) {
        if (!StringUtils.hasText(v)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, msg);
        }
    }

    private static String emptyToNull(String v) {
        return StringUtils.hasText(v) ? v.trim() : null;
    }
}
