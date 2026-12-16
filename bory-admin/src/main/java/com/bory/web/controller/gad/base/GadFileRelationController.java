package com.bory.web.controller.gad.base;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.base.file.constants.FilePermissions;
import com.bory.gad.base.file.dto.FileRelationBindRequest;
import com.bory.gad.base.file.dto.FileRelationQuery;
import com.bory.gad.base.file.service.IFileRelationService;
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
 * GAD-01 公共附件关系接口（批次 01 公共基础表）。
 *
 * <p>跨业务域的文件绑定 / 解绑 / 查询：绑定按文件版本去重；解绑仅限有效状态并保留记录（INACTIVE）。
 */
@RestController
@RequestMapping("/gad/base/file-relation")
public class GadFileRelationController extends BaseController {

    private final IFileRelationService fileRelationService;

    public GadFileRelationController(IFileRelationService fileRelationService) {
        this.fileRelationService = fileRelationService;
    }

    @PreAuthorize("@ss.hasPermi('" + FilePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(FileRelationQuery query) {
        return getDataTable(fileRelationService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + FilePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(fileRelationService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + FilePermissions.BIND + "')")
    @Log(title = "GAD附件关联绑定", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/bind")
    public AjaxResult bind(@RequestBody FileRelationBindRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(fileRelationService.bind(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + FilePermissions.UNBIND + "')")
    @Log(title = "GAD附件关联解绑", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/unbind")
    public AjaxResult unbind(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        fileRelationService.unbind(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }
}
