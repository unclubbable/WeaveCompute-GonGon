package com.zhishuan.model.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.repo.CatalogRepository;
import com.zhishuan.model.repo.ChannelRepository;
import com.zhishuan.model.repo.ContractRepository;
import com.zhishuan.model.repo.ModelRouteRepository;
import com.zhishuan.model.repo.ProviderRepository;
import com.zhishuan.model.support.LogoUrlValidator;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class CatalogAdminService {

    private static final Set<String> CATEGORIES = Set.of("TEXT", "IMAGE", "VIDEO", "AUDIO", "EMBEDDING");

    private final CatalogRepository catalogRepository;
    private final ProviderRepository providerRepository;
    private final ContractRepository contractRepository;
    private final ChannelRepository channelRepository;
    private final ModelRouteRepository modelRouteRepository;
    private final PlazaCatalogCache plazaCatalogCache;

    public CatalogAdminService(CatalogRepository catalogRepository,
                               ProviderRepository providerRepository,
                               ContractRepository contractRepository,
                               ChannelRepository channelRepository,
                               ModelRouteRepository modelRouteRepository,
                               PlazaCatalogCache plazaCatalogCache) {
        this.catalogRepository = catalogRepository;
        this.providerRepository = providerRepository;
        this.contractRepository = contractRepository;
        this.channelRepository = channelRepository;
        this.modelRouteRepository = modelRouteRepository;
        this.plazaCatalogCache = plazaCatalogCache;
    }

    public List<Map<String, Object>> list(Long providerId, Integer status, Integer visibleC, Integer visibleB, Integer hotPick) {
        List<Map<String, Object>> rows = catalogRepository.list(providerId, status, visibleC, visibleB, hotPick);
        List<Map<String, Object>> out = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            out.add(enrich(row));
        }
        return out;
    }

    public Map<String, Object> get(long id) {
        Map<String, Object> row = catalogRepository.findById(id);
        if (row == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "模型不存在");
        }
        return enrich(row);
    }

    public Map<String, Object> create(String modelCode, String displayName, String brief,
                                      String category, String series, String inputModalities,
                                      String outputModalities, String scenes, String supportParams,
                                      String routeBlurb,
                                      Long providerId, Long contractId, Long channelId, List<Long> channelIds,
                                      long priceIn, long priceOut,
                                      Long officialPriceIn, Long officialPriceOut, String badgeText,
                                      Integer ctxLength, String paramNote, String logoUrl, String markLetter,
                                      Integer hotPick, Integer visibleC, Integer visibleB, Integer chatEnabled,
                                      Integer status, Integer sortNo) {
        String code = requireCode(modelCode);
        requireText(displayName, "展示名称不能为空");
        if (catalogRepository.existsByModelCode(code, null)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "modelCode 已存在");
        }
        if (priceIn < 0 || priceOut < 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "售价不能为负");
        }
        if ((officialPriceIn != null && officialPriceIn < 0) || (officialPriceOut != null && officialPriceOut < 0)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "官方参考价不能为负");
        }
        String normalizedCategory = normalizeCategory(category, "TEXT");
        String normalizedLogoUrl = LogoUrlValidator.normalizeAndValidate(logoUrl);

        ResolvedLinks links = resolveLinks(providerId, contractId, channelId, channelIds);

        int st = status == null ? 0 : status;
        int hot = hotPick == null ? 0 : hotPick;
        int vc = visibleC == null ? 1 : visibleC;
        int vb = visibleB == null ? 1 : visibleB;
        int chat = chatEnabled == null ? 1 : chatEnabled;
        int sort = sortNo == null ? 0 : sortNo;

        validateShelfLinks(st, links.providerId, links.contractId, links.primaryChannelId, priceIn, priceOut);

        long id = catalogRepository.insert(
                code, displayName.trim(), emptyToNull(brief),
                normalizedCategory, emptyToNull(series), emptyToNull(inputModalities), emptyToNull(outputModalities),
                emptyToNull(scenes), emptyToNull(supportParams), emptyToNull(routeBlurb),
                links.providerId, links.contractId, links.primaryChannelId,
                priceIn, priceOut, officialPriceIn, officialPriceOut, emptyToNull(badgeText),
                ctxLength, emptyToNull(paramNote), normalizedLogoUrl, emptyToNull(markLetter),
                hot, vc, vb, chat, st, sort
        );
        replaceRoutes(id, links.allChannelIds, priceIn, priceOut, ctxLength);
        plazaCatalogCache.evict();
        return get(id);
    }

    public Map<String, Object> update(long id, String modelCode, String displayName, String brief,
                                      String category, String series, String inputModalities,
                                      String outputModalities, String scenes, String supportParams,
                                      String routeBlurb,
                                      Long providerId, Long contractId, Long channelId, List<Long> channelIds,
                                      long priceIn, long priceOut,
                                      Long officialPriceIn, Long officialPriceOut, String badgeText,
                                      Integer ctxLength, String paramNote, String logoUrl, String markLetter,
                                      Integer hotPick, Integer visibleC, Integer visibleB, Integer chatEnabled,
                                      Integer status, Integer sortNo) {
        Map<String, Object> existing = catalogRepository.findById(id);
        if (existing == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "模型不存在");
        }
        String code = requireCode(modelCode);
        requireText(displayName, "展示名称不能为空");
        if (catalogRepository.existsByModelCode(code, id)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "modelCode 已存在");
        }
        if (priceIn < 0 || priceOut < 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "售价不能为负");
        }
        if ((officialPriceIn != null && officialPriceIn < 0) || (officialPriceOut != null && officialPriceOut < 0)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "官方参考价不能为负");
        }
        String existingCategory = existing.get("category") == null ? "TEXT" : String.valueOf(existing.get("category"));
        String normalizedCategory = normalizeCategory(category, normalizeCategory(existingCategory, "TEXT"));
        String normalizedLogoUrl = LogoUrlValidator.normalizeAndValidate(logoUrl);

        ResolvedLinks links = resolveLinks(providerId, contractId, channelId, channelIds);

        int st = status == null ? ((Number) existing.get("status")).intValue() : status;
        int hot = hotPick == null ? ((Number) existing.get("hotPick")).intValue() : hotPick;
        int vc = visibleC == null ? ((Number) existing.get("visibleC")).intValue() : visibleC;
        int vb = visibleB == null ? ((Number) existing.get("visibleB")).intValue() : visibleB;
        int chat = chatEnabled == null ? ((Number) existing.get("chatEnabled")).intValue() : chatEnabled;
        int sort = sortNo == null ? ((Number) existing.get("sortNo")).intValue() : sortNo;

        validateShelfLinks(st, links.providerId, links.contractId, links.primaryChannelId, priceIn, priceOut);

        catalogRepository.update(
                id, code, displayName.trim(), emptyToNull(brief),
                normalizedCategory, emptyToNull(series), emptyToNull(inputModalities), emptyToNull(outputModalities),
                emptyToNull(scenes), emptyToNull(supportParams), emptyToNull(routeBlurb),
                links.providerId, links.contractId, links.primaryChannelId,
                priceIn, priceOut, officialPriceIn, officialPriceOut, emptyToNull(badgeText),
                ctxLength, emptyToNull(paramNote), normalizedLogoUrl, emptyToNull(markLetter),
                hot, vc, vb, chat, st, sort
        );
        replaceRoutes(id, links.allChannelIds, priceIn, priceOut, ctxLength);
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

    private Map<String, Object> enrich(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>(row);
        long providerId = ((Number) row.get("providerId")).longValue();
        Map<String, Object> provider = providerRepository.findById(providerId);
        if (provider != null) {
            out.put("providerName", provider.get("name"));
            out.put("providerShort", provider.get("shortName"));
            out.put("providerLogo", provider.get("logoUrl"));
        }
        Object contractIdObj = row.get("contractId");
        if (contractIdObj != null) {
            Map<String, Object> contract = contractRepository.findById(((Number) contractIdObj).longValue());
            if (contract != null) {
                out.put("contractTitle", contract.get("title"));
                out.put("costIn", contract.get("costIn"));
                out.put("costOut", contract.get("costOut"));
            }
        }
        Object channelIdObj = row.get("channelId");
        if (channelIdObj != null) {
            Map<String, Object> channel = channelRepository.findById(((Number) channelIdObj).longValue());
            if (channel != null) {
                out.put("channelName", channel.get("name"));
            }
        }
        long catalogId = ((Number) row.get("id")).longValue();
        List<Long> channelIds = new ArrayList<>();
        if (channelIdObj != null) {
            channelIds.add(((Number) channelIdObj).longValue());
        }
        for (Map<String, Object> route : modelRouteRepository.listByCatalogId(catalogId)) {
            Object cid = route.get("channelId");
            if (cid == null) {
                continue;
            }
            long c = ((Number) cid).longValue();
            if (!channelIds.contains(c)) {
                channelIds.add(c);
            }
        }
        out.put("channelIds", channelIds);
        return out;
    }

    /**
     * 目录只选渠道：厂商取自主渠道；合同取该厂商当前生效合同。
     */
    private ResolvedLinks resolveLinks(Long providerId, Long contractId, Long channelId, List<Long> channelIds) {
        List<Long> ids = new ArrayList<>();
        if (channelIds != null) {
            for (Long id : channelIds) {
                if (id != null && !ids.contains(id)) {
                    ids.add(id);
                }
            }
        }
        if (ids.isEmpty() && channelId != null) {
            ids.add(channelId);
        }
        if (ids.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请至少选择一条渠道");
        }

        Long primary = ids.get(0);
        Map<String, Object> primaryChannel = channelRepository.findById(primary);
        if (primaryChannel == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "主渠道不存在");
        }
        long resolvedProviderId = ((Number) primaryChannel.get("providerId")).longValue();
        if (providerId != null && providerId != resolvedProviderId) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "所选渠道不属于指定厂商");
        }
        if (!providerRepository.exists(resolvedProviderId)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "厂商不存在");
        }

        for (Long cid : ids) {
            Map<String, Object> ch = channelRepository.findById(cid);
            if (ch == null) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "渠道不存在: " + cid);
            }
            if (((Number) ch.get("providerId")).longValue() != resolvedProviderId) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "多渠道必须属于同一厂商");
            }
        }

        Long resolvedContractId = contractId;
        if (resolvedContractId == null) {
            Map<String, Object> active = contractRepository.findActiveByProvider(resolvedProviderId);
            if (active != null) {
                resolvedContractId = ((Number) active.get("id")).longValue();
            }
        } else {
            Map<String, Object> contract = contractRepository.findById(resolvedContractId);
            if (contract == null) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "合同不存在");
            }
            if (((Number) contract.get("providerId")).longValue() != resolvedProviderId) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "合同所属厂商与渠道厂商不一致");
            }
        }

        return new ResolvedLinks(resolvedProviderId, resolvedContractId, primary, ids);
    }

    private void replaceRoutes(long catalogId, List<Long> channelIds, long priceIn, long priceOut, Integer ctxLength) {
        modelRouteRepository.deleteByCatalogId(catalogId);
        int sort = channelIds.size() * 10;
        for (Long cid : channelIds) {
            Map<String, Object> ch = channelRepository.findById(cid);
            String name = ch == null ? ("渠道#" + cid) : String.valueOf(ch.get("name"));
            modelRouteRepository.insertSimple(catalogId, cid, name, priceIn, priceOut, ctxLength, sort);
            sort -= 10;
        }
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
            throw new BusinessException(ResultCode.PARAM_ERROR, "上架失败：该厂商没有生效合同，请先在「厂商合同」建生效合同");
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
            throw new BusinessException(ResultCode.PARAM_ERROR, "上架售价不能低于合同采购价（用户付的钱不能低于平台付给上游的钱）");
        }
    }

    private static String requireCode(String modelCode) {
        if (!StringUtils.hasText(modelCode)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "modelCode 不能为空");
        }
        return modelCode.trim();
    }

    private static String normalizeCategory(String raw, String fallback) {
        if (!StringUtils.hasText(raw)) {
            return fallback;
        }
        String category = raw.trim().toUpperCase(Locale.ROOT);
        if (!CATEGORIES.contains(category)) {
            throw new BusinessException(ResultCode.PARAM_ERROR,
                    "category 仅支持 TEXT/IMAGE/VIDEO/AUDIO/EMBEDDING");
        }
        return category;
    }

    private static void requireText(String v, String msg) {
        if (!StringUtils.hasText(v)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, msg);
        }
    }

    private static String emptyToNull(String v) {
        return StringUtils.hasText(v) ? v.trim() : null;
    }

    private static final class ResolvedLinks {
        final long providerId;
        final Long contractId;
        final Long primaryChannelId;
        final List<Long> allChannelIds;

        ResolvedLinks(long providerId, Long contractId, Long primaryChannelId, List<Long> allChannelIds) {
            this.providerId = providerId;
            this.contractId = contractId;
            this.primaryChannelId = primaryChannelId;
            this.allChannelIds = allChannelIds;
        }
    }
}
