package com.zhishuan.model.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.config.StorageProperties;
import com.zhishuan.model.repo.CatalogRepository;
import com.zhishuan.model.repo.ChannelKeyRepository;
import com.zhishuan.model.repo.ChannelRepository;
import com.zhishuan.model.repo.ContractRepository;
import com.zhishuan.model.repo.FileRepository;
import com.zhishuan.model.repo.ModelRouteRepository;
import com.zhishuan.model.repo.ProviderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SupplyAdminServiceEvictTest {

    private static final String PNG_DATA_URL = "data:image/png;base64,"
            + "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGNQTX4NAAIkAXSaGkHUAAAAAElFTkSuQmCC";

    private ProviderRepository providerRepository;
    private PlazaCatalogCache plazaCatalogCache;
    private SupplyAdminService service;

    @BeforeEach
    void setUp() {
        providerRepository = mock(ProviderRepository.class);
        plazaCatalogCache = mock(PlazaCatalogCache.class);
        service = new SupplyAdminService(
                providerRepository,
                mock(ContractRepository.class),
                mock(FileRepository.class),
                mock(ChannelRepository.class),
                mock(ChannelKeyRepository.class),
                mock(CatalogRepository.class),
                mock(ModelRouteRepository.class),
                mock(StorageProperties.class),
                plazaCatalogCache
        );
    }

    @Test
    void createProviderEvictsShelfCacheAndNormalizesBlankLogoToNull() {
        when(providerRepository.insert(eq("厂商新"), eq("新"), isNull(), isNull(), isNull(), eq(1))).thenReturn(1L);
        when(providerRepository.findById(1L)).thenReturn(providerRow(1L, "厂商新", ""));

        Map<String, Object> created = service.createProvider("厂商新", "新", "   ", null, null, 1);

        assertEquals("厂商新", created.get("name"));
        verify(providerRepository).insert(eq("厂商新"), eq("新"), isNull(), isNull(), isNull(), eq(1));
        verify(plazaCatalogCache).evict();
    }

    @Test
    void updateProviderPersistsValidDataUrlAndEvictsShelfCache() {
        when(providerRepository.findById(2L)).thenReturn(providerRow(2L, "厂商新", ""));

        service.updateProvider(2L, "厂商新", "新", PNG_DATA_URL, null, null, 1);

        verify(providerRepository).update(eq(2L), eq("厂商新"), eq("新"), eq(PNG_DATA_URL),
                isNull(), isNull(), eq(1));
        verify(plazaCatalogCache).evict();
    }

    @Test
    void setProviderStatusEvictsShelfCache() {
        when(providerRepository.findById(2L)).thenReturn(providerRow(2L, "厂商新", ""));

        service.setProviderStatus(2L, 0);

        verify(providerRepository).updateStatus(2L, 0);
        verify(plazaCatalogCache).evict();
    }

    @Test
    void providerWritesRejectSvgLogoBeforePersistingOrEvicting() {
        String svgDataUrl = "data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciPjwvc3ZnPg==";

        BusinessException created = assertThrows(BusinessException.class,
                () -> service.createProvider("厂商新", "新", svgDataUrl, null, null, 1));
        BusinessException updated = assertThrows(BusinessException.class,
                () -> service.updateProvider(2L, "厂商新", "新", svgDataUrl, null, null, 1));

        assertEquals(ResultCode.PARAM_ERROR.getCode(), created.getCode());
        assertEquals(ResultCode.PARAM_ERROR.getCode(), updated.getCode());
        verify(providerRepository, never()).insert(anyString(), any(), any(), any(), any(), anyInt());
        verify(providerRepository, never()).update(anyLong(), anyString(), any(), any(), any(), any(), anyInt());
        verifyNoInteractions(plazaCatalogCache);
    }

    private static Map<String, Object> providerRow(long id, String name, String logo) {
        Map<String, Object> row = new HashMap<>();
        row.put("id", id);
        row.put("name", name);
        row.put("shortName", "新");
        row.put("logoUrl", logo);
        return row;
    }
}
