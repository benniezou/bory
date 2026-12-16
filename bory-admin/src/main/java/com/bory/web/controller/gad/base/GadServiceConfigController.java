package com.bory.web.controller.gad.base;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.base.config.constants.ConfigPermissions;
import com.bory.gad.base.config.dto.ServiceConfigQuery;
import com.bory.gad.base.config.dto.ServiceConfigUpsertRequest;
import com.bory.gad.base.config.service.IServiceConfigService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 行政服务配置接口（GAD-01.09）。
 *
 * <p>按公司维度维护 (config_group, config_key) 唯一配置项；修改递增版本并写历史，启用/停用切换 is_enabled。
 */
@RestController
@RequestMapping("/gad/base/service-config")
public class GadServiceConfigController extends BaseController {

    private final IServiceConfigService configService;

    public GadServiceConfigController(IServiceConfigService configService) {
        this.configService = configService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + ConfigPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ServiceConfigQuery query) {
        return getDataTable(configService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ConfigPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(configService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ConfigPermissions.HISTORY + "')")
    @GetMapping("/{id}/history")
    public AjaxResult history(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(configService.history(companyId, id));
    }

    /** 解析启用配置值；未找到抛出业务异常。 */
    @PreAuthorize("@ss.hasPermi('" + ConfigPermissions.VALUE + "')")
    @GetMapping("/value")
    public AjaxResult value(@RequestParam("companyId") Long companyId,
                            @RequestParam("configGroup") String configGroup,
                            @RequestParam("configKey") String configKey) {
        return AjaxResult.success(configService.resolveValue(companyId, configGroup, configKey));
    }

    // ------------------------------------------------------------ 写动作

    @PreAuthorize("@ss.hasPermi('" + ConfigPermissions.ADD + "')")
    @Log(title = "行政服务配置新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ServiceConfigUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(configService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ConfigPermissions.EDIT + "')")
    @Log(title = "行政服务配置修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ServiceConfigUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        configService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ConfigPermissions.ENABLE + "')")
    @Log(title = "行政服务配置启用", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/enable")
    public AjaxResult enable(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        configService.enable(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ConfigPermissions.ENABLE + "')")
    @Log(title = "行政服务配置停用", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/disable")
    public AjaxResult disable(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        configService.disable(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
