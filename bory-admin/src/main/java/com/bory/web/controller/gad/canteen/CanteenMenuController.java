package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.base.constants.CanteenMenuPermissions;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenMenuQuery;
import com.bory.gad.canteen.base.dto.CanteenMenuUpsertRequest;
import com.bory.gad.canteen.base.service.ICanteenMenuService;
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
 * 餐厅菜单接口（GAD-07 批次7A）。
 *
 * <p>仅草稿菜单允许修改；发布需至少一条明细；到期失效与取消按状态矩阵流转；写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/menu")
public class CanteenMenuController extends BaseController {

    private final ICanteenMenuService menuService;

    public CanteenMenuController(ICanteenMenuService menuService) {
        this.menuService = menuService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMenuPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenMenuQuery query) {
        return getDataTable(menuService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMenuPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(menuService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMenuPermissions.ADD + "')")
    @Log(title = "餐厅菜单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CanteenMenuUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(menuService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMenuPermissions.EDIT + "')")
    @Log(title = "餐厅菜单修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody CanteenMenuUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        menuService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMenuPermissions.PUBLISH + "')")
    @Log(title = "餐厅菜单发布", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/publish")
    public AjaxResult publish(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) CanteenActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        menuService.publish(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMenuPermissions.EXPIRE + "')")
    @Log(title = "餐厅菜单失效", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/expire")
    public AjaxResult expire(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) CanteenActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        menuService.expire(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMenuPermissions.CANCEL + "')")
    @Log(title = "餐厅菜单取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) CanteenActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        menuService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
