package com.zhishuan.model.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class PlazaCatalogCacheKeyTest {

    @Test
    void shelfCacheKeyIsVersion2SoOldV1EntriesAreNotRead() {
        assertEquals("zhishuan:model:plaza:shelf:v2", PlazaCatalogCache.KEY_SHELF);
        assertNotEquals("zhishuan:model:plaza:shelf:v1", PlazaCatalogCache.KEY_SHELF);
    }
}
