package com.zhishuan.model.service;

import com.zhishuan.model.repo.CatalogRepository;
import com.zhishuan.model.repo.ModelRouteRepository;
import com.zhishuan.model.repo.ProviderRepository;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CatalogPlazaServiceLogosTest {

    private static final String MODEL_LOGO = "data:image/png;base64,MODELLOGO";
    private static final String PROVIDER_LOGO = "data:image/png;base64,PROVIDERLOGO";

    @Test
    @SuppressWarnings("unchecked")
    void shelfAndDetailCacheDataContainLogoUrlAndProviderLogo() {
        CatalogRepository catalogRepository = mock(CatalogRepository.class);
        ProviderRepository providerRepository = mock(ProviderRepository.class);
        ModelRouteRepository routeRepository = mock(ModelRouteRepository.class);
        PlazaCatalogCache cache = mock(PlazaCatalogCache.class);

        Map<String, Object> row = new HashMap<>();
        row.put("id", 1L);
        row.put("modelCode", "logo-model");
        row.put("displayName", "Logo 模型");
        row.put("category", "TEXT");
        row.put("providerId", 7L);
        row.put("providerName", "验收厂商Z");
        row.put("providerShort", "Z");
        row.put("logoUrl", MODEL_LOGO);
        row.put("providerLogo", PROVIDER_LOGO);
        when(catalogRepository.listPlaza(null, null, null)).thenReturn(List.of(row));
        when(routeRepository.listActiveByCatalogId(anyLong())).thenReturn(List.of());
        when(cache.getOrLoad(any())).thenAnswer(invocation ->
                ((Supplier<List<Map<String, Object>>>) invocation.getArgument(0)).get());

        CatalogPlazaService service = new CatalogPlazaService(catalogRepository, providerRepository,
                routeRepository, cache);

        List<Map<String, Object>> shelf = service.shelfAll();
        assertEquals(1, shelf.size());
        assertEquals(MODEL_LOGO, shelf.get(0).get("logoUrl"));
        assertEquals(PROVIDER_LOGO, shelf.get(0).get("providerLogo"));
        assertEquals("Z", shelf.get(0).get("providerShort"));

        Map<String, Object> detail = service.getByCode("logo-model");
        assertEquals(MODEL_LOGO, detail.get("logoUrl"));
        assertEquals(PROVIDER_LOGO, detail.get("providerLogo"));
        assertEquals("Z", detail.get("providerShort"));
    }
}
