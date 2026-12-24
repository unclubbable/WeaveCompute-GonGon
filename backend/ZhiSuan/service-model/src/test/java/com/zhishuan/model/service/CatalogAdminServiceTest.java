package com.zhishuan.model.service;

import com.zhishuan.model.repo.CatalogRepository;
import com.zhishuan.model.repo.ChannelRepository;
import com.zhishuan.model.repo.ContractRepository;
import com.zhishuan.model.repo.ModelRouteRepository;
import com.zhishuan.model.repo.ProviderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CatalogAdminServiceTest {

    private static final String PNG_DATA_URL = "data:image/png;base64,"
            + "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGNQTX4NAAIkAXSaGkHUAAAAAElFTkSuQmCC";

    private CatalogRepository catalogRepository;
    private ProviderRepository providerRepository;
    private ContractRepository contractRepository;
    private ChannelRepository channelRepository;
    private ModelRouteRepository modelRouteRepository;
    private PlazaCatalogCache plazaCatalogCache;
    private CatalogAdminService service;

    @BeforeEach
    void setUp() {
        catalogRepository = mock(CatalogRepository.class);
        providerRepository = mock(ProviderRepository.class);
        contractRepository = mock(ContractRepository.class);
        channelRepository = mock(ChannelRepository.class);
        modelRouteRepository = mock(ModelRouteRepository.class);
        plazaCatalogCache = mock(PlazaCatalogCache.class);
        service = new CatalogAdminService(catalogRepository, providerRepository, contractRepository,
                channelRepository, modelRouteRepository, plazaCatalogCache);

        Map<String, Object> channel = new HashMap<>();
        channel.put("id", 11L);
        channel.put("name", "渠道A");
        channel.put("providerId", 7L);
        channel.put("status", 1);
        when(channelRepository.findById(11L)).thenReturn(channel);

        Map<String, Object> provider = new HashMap<>();
        provider.put("id", 7L);
        provider.put("name", "验收厂商Z");
        provider.put("shortName", "Z");
        provider.put("logoUrl", PNG_DATA_URL);
        when(providerRepository.exists(7L)).thenReturn(true);
        when(providerRepository.findById(7L)).thenReturn(provider);

        Map<String, Object> contract = new HashMap<>();
        contract.put("id", 21L);
        contract.put("providerId", 7L);
        contract.put("status", 1);
        contract.put("costIn", 100L);
        contract.put("costOut", 200L);
        when(contractRepository.findActiveByProvider(7L)).thenReturn(contract);
        when(modelRouteRepository.listByCatalogId(anyLong())).thenReturn(List.of());
    }

    @Test
    void createPersistsEditableFacetFieldsAndDefaultsBlankCategoryToText() {
        when(catalogRepository.existsByModelCode("new-model", null)).thenReturn(false);
        when(catalogRepository.insert(
                anyString(), anyString(), any(), any(), any(), any(), any(), any(), any(), any(),
                anyLong(), any(), any(), anyLong(), anyLong(), any(), any(), any(), any(), any(), any(), any(),
                anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()
        )).thenReturn(42L);
        Map<String, Object> saved = new HashMap<>();
        saved.put("id", 42L);
        saved.put("providerId", 7L);
        saved.put("logoUrl", PNG_DATA_URL);
        when(catalogRepository.findById(42L)).thenReturn(saved);

        Map<String, Object> result = service.create("new-model", "新模型", null,
                null, "GLM", "TEXT,IMAGE", "TEXT", "对话", "temperature", "路由说明",
                null, null, null, List.of(11L), 120, 180,
                null, null, null, 200000, "备注", PNG_DATA_URL, "N",
                1, 1, 1, 1, null, 5);

        verify(catalogRepository).insert(
                eq("new-model"), eq("新模型"), isNull(),
                eq("TEXT"), eq("GLM"), eq("TEXT,IMAGE"), eq("TEXT"), eq("对话"), eq("temperature"), eq("路由说明"),
                eq(7L), eq(21L), eq(11L), eq(120L), eq(180L),
                isNull(), isNull(), isNull(), eq(200000), eq("备注"), eq(PNG_DATA_URL), eq("N"),
                eq(1), eq(1), eq(1), eq(1), eq(0), eq(5)
        );
        verify(modelRouteRepository).deleteByCatalogId(42L);
        verify(modelRouteRepository).insertSimple(eq(42L), eq(11L), eq("渠道A"),
                eq(120L), eq(180L), eq(200000), anyInt());
        verify(plazaCatalogCache).evict();
        assertEquals("验收厂商Z", result.get("providerName"));
        assertEquals("Z", result.get("providerShort"));
        assertEquals(PNG_DATA_URL, result.get("providerLogo"));
        assertEquals(PNG_DATA_URL, result.get("logoUrl"));
    }

    @Test
    void updatePreservesExistingCategoryWhenBlankAndPersistsNewFields() {
        Map<String, Object> existing = new HashMap<>();
        existing.put("id", 42L);
        existing.put("providerId", 7L);
        existing.put("category", "IMAGE");
        existing.put("status", 0);
        existing.put("hotPick", 0);
        existing.put("visibleC", 1);
        existing.put("visibleB", 1);
        existing.put("chatEnabled", 1);
        existing.put("sortNo", 0);
        when(catalogRepository.findById(42L)).thenReturn(existing);
        when(catalogRepository.existsByModelCode("new-model", 42L)).thenReturn(false);

        service.update(42L, "new-model", "新模型", "brief",
                null, "Kimi", "TEXT", "TEXT", "检索", null, "新路由",
                null, null, null, List.of(11L), 120, 180,
                null, null, null, 32000, "备注", PNG_DATA_URL, "K",
                null, null, null, null, null, null);

        verify(catalogRepository).update(
                eq(42L), eq("new-model"), eq("新模型"), eq("brief"),
                eq("IMAGE"), eq("Kimi"), eq("TEXT"), eq("TEXT"), eq("检索"), isNull(), eq("新路由"),
                eq(7L), eq(21L), eq(11L), eq(120L), eq(180L),
                isNull(), isNull(), isNull(), eq(32000), eq("备注"), eq(PNG_DATA_URL), eq("K"),
                eq(0), eq(1), eq(1), eq(1), eq(0), eq(0)
        );
        verify(modelRouteRepository).deleteByCatalogId(42L);
        verify(modelRouteRepository).insertSimple(eq(42L), eq(11L), eq("渠道A"),
                eq(120L), eq(180L), eq(32000), anyInt());
        verify(plazaCatalogCache).evict();
    }
}
