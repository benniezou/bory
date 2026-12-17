package com.bory.web.controller.gad.affair;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.affair.history.constants.AffairHistoryPermissions;
import com.bory.gad.affair.history.dto.AffairFileBindRequest;
import com.bory.gad.affair.history.dto.AffairFileUnbindRequest;
import com.bory.gad.affair.history.dto.AffairHistoryQuery;
import com.bory.gad.affair.history.service.IAffairFileService;
import com.bory.gad.affair.history.service.IAffairHistoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 行政事务业务历史与档案附件关联接口（GAD-09 批次2B）。
 *
 * <p>业务历史只追加、按公司隔离；附件关联同业务对象同附件唯一，已解绑可重新绑定（复用原记录激活）。
 */
@RestController
@RequestMapping("/gad/affair/history")
public class AffairHistoryController extends BaseController {

    private final IAffairHistoryService historyService;

    private final IAffairFileService fileService;

    public AffairHistoryController(IAffairHistoryService historyService, IAffairFileService fileService) {
        this.historyService = historyService;
        this.fileService = fileService;
    }

    @PreAuthorize("@ss.hasPermi('" + AffairHistoryPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(AffairHistoryQuery query) {
        return getDataTable(historyService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + AffairHistoryPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(historyService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + AffairHistoryPermissions.QUERY + "')")
    @GetMapping("/files")
    public AjaxResult files(@RequestParam("companyId") Long companyId,
                            @RequestParam("businessType") String businessType,
                            @RequestParam("businessId") Long businessId) {
        return AjaxResult.success(fileService.list(companyId, businessType, businessId));
    }

    @PreAuthorize("@ss.hasPermi('" + AffairHistoryPermissions.FILE_BIND + "')")
    @Log(title = "行政事务档案附件绑定", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/files/bind")
    public AjaxResult bindFile(@RequestBody AffairFileBindRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        return AjaxResult.success(fileService.bind(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + AffairHistoryPermissions.FILE_UNBIND + "')")
    @Log(title = "行政事务档案附件解绑", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @PostMapping("/files/unbind")
    public AjaxResult unbindFile(@RequestBody AffairFileUnbindRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        fileService.unbind(request, idempotencyKey);
        return AjaxResult.success();
    }
}
