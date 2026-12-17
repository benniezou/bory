package com.bory.web.controller.gad.base;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.base.idempotency.constants.IdempotencyRecordPermissions;
import com.bory.gad.base.idempotency.dto.IdempotencyAcquireRequest;
import com.bory.gad.base.idempotency.dto.IdempotencyCompleteRequest;
import com.bory.gad.base.idempotency.dto.IdempotencyFailRequest;
import com.bory.gad.base.idempotency.dto.IdempotencyRecordQuery;
import com.bory.gad.base.idempotency.service.IIdempotencyRecordService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GAD-01 公共业务幂等控制接口（批次 01 公共基础表 / 批次 10 后端落地）。
 *
 * <p>按 (companyId, idempotencyKey) 占用 / 完成 / 失败推进状态：SUCCESS 重放原结果、
 * PROCESSING 拒绝重复执行、FAILED 允许同摘要重试复位；不提供物理删除入口。
 */
@RestController
@RequestMapping("/gad/base/idempotency-record")
public class GadIdempotencyRecordController extends BaseController {

    private final IIdempotencyRecordService idempotencyRecordService;

    public GadIdempotencyRecordController(IIdempotencyRecordService idempotencyRecordService) {
        this.idempotencyRecordService = idempotencyRecordService;
    }

    @PreAuthorize("@ss.hasPermi('" + IdempotencyRecordPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(IdempotencyRecordQuery query) {
        return getDataTable(idempotencyRecordService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + IdempotencyRecordPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(idempotencyRecordService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + IdempotencyRecordPermissions.ACQUIRE + "')")
    @Log(title = "GAD幂等记录占用", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/acquire")
    public AjaxResult acquire(@RequestBody IdempotencyAcquireRequest request) {
        return AjaxResult.success(idempotencyRecordService.acquire(request));
    }

    @PreAuthorize("@ss.hasPermi('" + IdempotencyRecordPermissions.COMPLETE + "')")
    @Log(title = "GAD幂等记录完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/complete")
    public AjaxResult complete(@RequestBody IdempotencyCompleteRequest request) {
        return AjaxResult.success(idempotencyRecordService.complete(request));
    }

    @PreAuthorize("@ss.hasPermi('" + IdempotencyRecordPermissions.FAIL + "')")
    @Log(title = "GAD幂等记录失败", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/fail")
    public AjaxResult fail(@RequestBody IdempotencyFailRequest request) {
        return AjaxResult.success(idempotencyRecordService.fail(request));
    }
}
