package com.zhishuan.model.web;

import com.zhishuan.common.result.Result;
import com.zhishuan.model.service.CatalogPlazaService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * C 端模型广场（无需登录）：只读已上架且 visible_c=1 的目录；列表走 Redis 缓存。
 */
@RestController
@RequestMapping("/api/model/catalog")
public class PlazaCatalogController {

    private final CatalogPlazaService catalogPlazaService;

    public PlazaCatalogController(CatalogPlazaService catalogPlazaService) {
        this.catalogPlazaService = catalogPlazaService;
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) String category,
                                                 @RequestParam(required = false) Long providerId,
                                                 @RequestParam(required = false) String series,
                                                 @RequestParam(required = false) String inputModality,
                                                 @RequestParam(required = false) String outputModality,
                                                 @RequestParam(required = false) String scene,
                                                 @RequestParam(required = false) String supportParam,
                                                 @RequestParam(required = false) Integer hotPick,
                                                 @RequestParam(required = false) Integer ctxMin,
                                                 @RequestParam(required = false) Long priceInMax,
                                                 @RequestParam(required = false) String q) {
        return Result.ok(catalogPlazaService.list(
                category, providerId, series, inputModality, outputModality,
                scene, supportParam, hotPick, ctxMin, priceInMax, q
        ));
    }

    @GetMapping("/facets")
    public Result<Map<String, Object>> facets() {
        return Result.ok(catalogPlazaService.facets());
    }

    @GetMapping("/providers")
    public Result<List<Map<String, Object>>> providers() {
        return Result.ok(catalogPlazaService.providers());
    }

    @GetMapping("/code/{modelCode}")
    public Result<Map<String, Object>> detail(@PathVariable String modelCode) {
        return Result.ok(catalogPlazaService.getByCode(modelCode));
    }
}
