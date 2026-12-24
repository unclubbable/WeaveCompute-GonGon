package com.zhishuan.model.web;

import com.zhishuan.common.result.Result;
import com.zhishuan.model.service.CatalogAdminService;
import com.zhishuan.model.web.dto.CatalogSaveRequest;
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

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/model/admin/catalog")
public class AdminCatalogController {

    private final CatalogAdminService catalogAdminService;

    public AdminCatalogController(CatalogAdminService catalogAdminService) {
        this.catalogAdminService = catalogAdminService;
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) Long providerId,
                                                  @RequestParam(required = false) Integer status,
                                                  @RequestParam(required = false) Integer visibleC,
                                                  @RequestParam(required = false) Integer visibleB,
                                                  @RequestParam(required = false) Integer hotPick) {
        return Result.ok(catalogAdminService.list(providerId, status, visibleC, visibleB, hotPick));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> get(@PathVariable long id) {
        return Result.ok(catalogAdminService.get(id));
    }

    @PostMapping
    public Result<Map<String, Object>> create(@Validated @RequestBody CatalogSaveRequest req) {
        return Result.ok(catalogAdminService.create(
                req.getModelCode(), req.getDisplayName(), req.getBrief(),
                req.getCategory(), req.getSeries(), req.getInputModalities(), req.getOutputModalities(),
                req.getScenes(), req.getSupportParams(), req.getRouteBlurb(),
                req.getProviderId(), req.getContractId(), req.getChannelId(), req.getChannelIds(),
                req.getPriceIn(), req.getPriceOut(),
                req.getOfficialPriceIn(), req.getOfficialPriceOut(), req.getBadgeText(),
                req.getCtxLength(), req.getParamNote(), req.getLogoUrl(), req.getMarkLetter(),
                req.getHotPick(), req.getVisibleC(), req.getVisibleB(), req.getChatEnabled(),
                req.getStatus(), req.getSortNo()
        ));
    }

    @PutMapping("/{id}")
    public Result<Map<String, Object>> update(@PathVariable long id,
                                              @Validated @RequestBody CatalogSaveRequest req) {
        return Result.ok(catalogAdminService.update(
                id, req.getModelCode(), req.getDisplayName(), req.getBrief(),
                req.getCategory(), req.getSeries(), req.getInputModalities(), req.getOutputModalities(),
                req.getScenes(), req.getSupportParams(), req.getRouteBlurb(),
                req.getProviderId(), req.getContractId(), req.getChannelId(), req.getChannelIds(),
                req.getPriceIn(), req.getPriceOut(),
                req.getOfficialPriceIn(), req.getOfficialPriceOut(), req.getBadgeText(),
                req.getCtxLength(), req.getParamNote(), req.getLogoUrl(), req.getMarkLetter(),
                req.getHotPick(), req.getVisibleC(), req.getVisibleB(), req.getChatEnabled(),
                req.getStatus(), req.getSortNo()
        ));
    }

    @PutMapping("/{id}/status")
    public Result<Map<String, Object>> status(@PathVariable long id,
                                              @Validated @RequestBody StatusRequest req) {
        return Result.ok(catalogAdminService.setStatus(id, req.getStatus()));
    }
}
