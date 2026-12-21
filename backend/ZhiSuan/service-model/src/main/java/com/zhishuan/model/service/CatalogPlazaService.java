package com.zhishuan.model.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.repo.CatalogRepository;
import com.zhishuan.model.repo.ModelRouteRepository;
import com.zhishuan.model.repo.ProviderRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CatalogPlazaService {

    private final CatalogRepository catalogRepository;
    private final ProviderRepository providerRepository;
    private final ModelRouteRepository modelRouteRepository;
    private final PlazaCatalogCache plazaCatalogCache;

    public CatalogPlazaService(CatalogRepository catalogRepository,
                               ProviderRepository providerRepository,
                               ModelRouteRepository modelRouteRepository,
                               PlazaCatalogCache plazaCatalogCache) {
        this.catalogRepository = catalogRepository;
        this.providerRepository = providerRepository;
        this.modelRouteRepository = modelRouteRepository;
        this.plazaCatalogCache = plazaCatalogCache;
    }

    /** 全量上架可见目录（走 Redis）。 */
    public List<Map<String, Object>> shelfAll() {
        return plazaCatalogCache.getOrLoad(this::loadShelfFromDb);
    }

    public List<Map<String, Object>> list(String category,
                                         Long providerId,
                                         String series,
                                         String inputModality,
                                         String outputModality,
                                         String scene,
                                         String supportParam,
                                         Integer hotPick,
                                         Integer ctxMin,
                                         Long priceInMax,
                                         String q) {
        return shelfAll().stream()
                .filter(m -> match(m, category, providerId, series, inputModality, outputModality,
                        scene, supportParam, hotPick, ctxMin, priceInMax, q))
                .collect(Collectors.toList());
    }

    public Map<String, Object> facets() {
        List<Map<String, Object>> all = shelfAll();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", all.size());
        out.put("categories", countBy(all, "category"));
        out.put("series", distinctSorted(all, "series"));
        out.put("inputModalities", distinctCsv(all, "inputModalities"));
        out.put("outputModalities", distinctCsv(all, "outputModalities"));
        out.put("scenes", distinctCsv(all, "scenes"));
        out.put("supportParams", distinctCsv(all, "supportParams"));
        out.put("providers", providersFrom(all));
        out.put("ctxBuckets", List.of(
                Map.of("id", "8k", "label", "≥8K", "min", 8_000),
                Map.of("id", "32k", "label", "≥32K", "min", 32_000),
                Map.of("id", "128k", "label", "≥128K", "min", 128_000),
                Map.of("id", "200k", "label", "≥200K", "min", 200_000)
        ));
        out.put("priceBuckets", List.of(
                Map.of("id", "lt1", "label", "输入 < ¥1/M", "maxCents", 100),
                Map.of("id", "lt2", "label", "输入 < ¥2/M", "maxCents", 200),
                Map.of("id", "lt5", "label", "输入 < ¥5/M", "maxCents", 500)
        ));
        return out;
    }

    public Map<String, Object> getByCode(String modelCode) {
        if (!StringUtils.hasText(modelCode)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "模型编码不能为空");
        }
        String code = modelCode.trim();
        for (Map<String, Object> m : shelfAll()) {
            if (code.equals(String.valueOf(m.get("modelCode")))) {
                return withRoutes(m);
            }
        }
        // 缓存可能过期或未命中：直查库
        Map<String, Object> row = catalogRepository.findByModelCode(code);
        if (row == null
                || ((Number) row.get("status")).intValue() != 1
                || ((Number) row.get("visibleC")).intValue() != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "模型不存在或未上架");
        }
        return withRoutes(toPublic(enrichProvider(row)));
    }

    /** 详情附带多供应商/线路；列表缓存不含 routes，避免膨胀。 */
    private Map<String, Object> withRoutes(Map<String, Object> model) {
        Map<String, Object> out = new LinkedHashMap<>(model);
        Long catalogId = asLong(model.get("id"));
        if (catalogId == null) {
            out.put("routes", List.of());
            return out;
        }
        List<Map<String, Object>> rows = modelRouteRepository.listActiveByCatalogId(catalogId);
        List<Map<String, Object>> routes = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            routes.add(toPublicRoute(row));
        }
        out.put("routes", routes);
        return out;
    }

    private static Map<String, Object> toPublicRoute(Map<String, Object> row) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", row.get("id"));
        m.put("displayName", row.get("displayName"));
        m.put("latencyMs", row.get("latencyMs"));
        m.put("throughput", row.get("throughput"));
        m.put("stability", row.get("stability"));
        m.put("ctxLength", row.get("ctxLength"));
        m.put("maxOut", row.get("maxOut"));
        m.put("priceIn", row.get("priceIn"));
        m.put("priceOut", row.get("priceOut"));
        m.put("priceCache", row.get("priceCache"));
        return m;
    }

    public List<Map<String, Object>> providers() {
        return providersFrom(shelfAll());
    }

    private List<Map<String, Object>> loadShelfFromDb() {
        List<Map<String, Object>> rows = catalogRepository.listPlaza(null, null, null);
        List<Map<String, Object>> out = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            out.add(toPublic(row));
        }
        return out;
    }

    private Map<String, Object> enrichProvider(Map<String, Object> row) {
        Map<String, Object> enriched = new HashMap<>(row);
        long pid = ((Number) row.get("providerId")).longValue();
        Map<String, Object> provider = providerRepository.findById(pid);
        if (provider != null) {
            enriched.put("providerName", provider.get("name"));
            enriched.put("providerShort", provider.get("shortName"));
            enriched.put("providerLogo", provider.get("logoUrl"));
        }
        return enriched;
    }

    private static boolean match(Map<String, Object> m,
                                 String category,
                                 Long providerId,
                                 String series,
                                 String inputModality,
                                 String outputModality,
                                 String scene,
                                 String supportParam,
                                 Integer hotPick,
                                 Integer ctxMin,
                                 Long priceInMax,
                                 String q) {
        if (StringUtils.hasText(category) && !"ALL".equalsIgnoreCase(category)
                && !category.equalsIgnoreCase(String.valueOf(m.get("category")))) {
            return false;
        }
        if (providerId != null && !providerId.equals(asLong(m.get("providerId")))) {
            return false;
        }
        if (StringUtils.hasText(series) && !series.equalsIgnoreCase(nullToEmpty(m.get("series")))) {
            return false;
        }
        if (StringUtils.hasText(inputModality) && !csvContains(m.get("inputModalities"), inputModality)) {
            return false;
        }
        if (StringUtils.hasText(outputModality) && !csvContains(m.get("outputModalities"), outputModality)) {
            return false;
        }
        if (StringUtils.hasText(scene) && !csvContains(m.get("scenes"), scene)) {
            return false;
        }
        if (StringUtils.hasText(supportParam) && !csvContains(m.get("supportParams"), supportParam)) {
            return false;
        }
        if (hotPick != null && !hotPick.equals(asInt(m.get("hotPick")))) {
            return false;
        }
        if (ctxMin != null) {
            Integer ctx = asInt(m.get("ctxLength"));
            if (ctx == null || ctx < ctxMin) {
                return false;
            }
        }
        if (priceInMax != null) {
            Long pin = asLong(m.get("priceIn"));
            if (pin == null || pin > priceInMax) {
                return false;
            }
        }
        if (StringUtils.hasText(q)) {
            String needle = q.trim().toLowerCase(Locale.ROOT);
            String hay = (nullToEmpty(m.get("displayName")) + " "
                    + nullToEmpty(m.get("modelCode")) + " "
                    + nullToEmpty(m.get("brief")) + " "
                    + nullToEmpty(m.get("series"))).toLowerCase(Locale.ROOT);
            if (!hay.contains(needle)) {
                return false;
            }
        }
        return true;
    }

    private static List<Map<String, Object>> providersFrom(List<Map<String, Object>> all) {
        Map<Long, Map<String, Object>> uniq = new LinkedHashMap<>();
        for (Map<String, Object> row : all) {
            Long pid = asLong(row.get("providerId"));
            if (pid == null || uniq.containsKey(pid)) {
                continue;
            }
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("id", pid);
            p.put("name", row.get("providerName"));
            p.put("shortName", row.get("providerShort"));
            uniq.put(pid, p);
        }
        return new ArrayList<>(uniq.values());
    }

    private static Map<String, Integer> countBy(List<Map<String, Object>> all, String key) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (Map<String, Object> row : all) {
            String v = nullToEmpty(row.get(key));
            if (!StringUtils.hasText(v)) {
                continue;
            }
            m.merge(v.toUpperCase(Locale.ROOT), 1, Integer::sum);
        }
        return m;
    }

    private static List<String> distinctSorted(List<Map<String, Object>> all, String key) {
        Set<String> set = new LinkedHashSet<>();
        for (Map<String, Object> row : all) {
            String v = nullToEmpty(row.get(key));
            if (StringUtils.hasText(v)) {
                set.add(v);
            }
        }
        return set.stream().sorted(String.CASE_INSENSITIVE_ORDER).collect(Collectors.toList());
    }

    private static List<String> distinctCsv(List<Map<String, Object>> all, String key) {
        Set<String> set = new LinkedHashSet<>();
        for (Map<String, Object> row : all) {
            for (String part : splitCsv(row.get(key))) {
                set.add(part);
            }
        }
        return set.stream().sorted(String.CASE_INSENSITIVE_ORDER).collect(Collectors.toList());
    }

    private static boolean csvContains(Object csv, String needle) {
        for (String part : splitCsv(csv)) {
            if (part.equalsIgnoreCase(needle)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> splitCsv(Object csv) {
        if (csv == null) {
            return List.of();
        }
        return Arrays.stream(String.valueOf(csv).split("[,，]"))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toList());
    }

    private static String nullToEmpty(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private static Long asLong(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number) {
            return ((Number) o).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(o));
        } catch (Exception e) {
            return null;
        }
    }

    private static Integer asInt(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number) {
            return ((Number) o).intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(o));
        } catch (Exception e) {
            return null;
        }
    }

    private static Map<String, Object> toPublic(Map<String, Object> row) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", row.get("id"));
        m.put("modelCode", row.get("modelCode"));
        m.put("displayName", row.get("displayName"));
        m.put("brief", row.get("brief"));
        m.put("category", row.get("category") == null ? "TEXT" : row.get("category"));
        m.put("series", row.get("series"));
        m.put("inputModalities", row.get("inputModalities"));
        m.put("outputModalities", row.get("outputModalities"));
        m.put("scenes", row.get("scenes"));
        m.put("supportParams", row.get("supportParams"));
        m.put("routeBlurb", row.get("routeBlurb"));
        m.put("providerId", row.get("providerId"));
        m.put("providerName", row.get("providerName"));
        m.put("providerShort", row.get("providerShort"));
        m.put("providerLogo", row.get("providerLogo"));
        m.put("priceIn", row.get("priceIn"));
        m.put("priceOut", row.get("priceOut"));
        m.put("officialPriceIn", row.get("officialPriceIn"));
        m.put("officialPriceOut", row.get("officialPriceOut"));
        m.put("badgeText", row.get("badgeText"));
        m.put("ctxLength", row.get("ctxLength"));
        m.put("paramNote", row.get("paramNote"));
        m.put("logoUrl", row.get("logoUrl"));
        m.put("markLetter", row.get("markLetter"));
        m.put("hotPick", row.get("hotPick"));
        m.put("chatEnabled", row.get("chatEnabled"));
        return m;
    }
}
