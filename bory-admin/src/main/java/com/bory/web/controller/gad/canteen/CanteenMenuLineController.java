package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.base.constants.CanteenMenuLinePermissions;
import com.bory.gad.canteen.base.dto.CanteenMenuLineQuery;
import com.bory.gad.canteen.base.dto.CanteenMenuLineUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.service.ICanteenMenuLineService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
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
 * 菜单明细接口（GAD-07 批次7A）。
 *
 * <p>仅草稿菜单允许维护明细；供餐日期须落在菜单生效范围内；同菜单同餐次同日期菜品唯一；
 * 写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/menu-line")
public class CanteenMenuLineController extends BaseController {

    private final ICanteenMenuLineService menuLineService;

    public CanteenMenuLineController(ICanteenMenuLineService menuLineService) {
        this.menuLineService = menuLineService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMenuLinePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenMenuLineQuery query) {
        return getDataTable(menuLineService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMenuLinePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(menuLineService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMenuLinePermissions.ADD + "')")
    @Log(title = "菜单明细新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CanteenMenuLineUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(menuLineService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMenuLinePermissions.EDIT + "')")
    @Log(title = "菜单明细修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody CanteenMenuLineUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        menuLineService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMenuLinePermissions.STATUS + "')")
    @Log(title = "菜单明细状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "targetStatus", required = false) String targetStatus,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) CanteenStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        CanteenStatusRequest statusRequest = request == null ? new CanteenStatusRequest() : request;
        if (StringUtils.hasText(targetStatus)) {
            statusRequest.setTargetStatus(targetStatus);
        }
        if (StringUtils.hasText(status)) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason)) {
            statusRequest.setReason(reason);
        }
        menuLineService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
