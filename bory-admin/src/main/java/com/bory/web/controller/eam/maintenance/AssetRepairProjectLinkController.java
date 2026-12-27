package com.bory.web.controller.eam.maintenance;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.eam.repair.domain.dto.RepairProjectLinkRequest;
import com.bory.eam.repair.service.IRepairProjectLinkService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 维修工单项目关联Controller（project_id 下沉方案 A，D08 端点）。
 * <p>
 * EAM 仅显式关联、无继承（PM-G79：sourceId 指点检记录，不是项目上游）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@RestController
@RequestMapping("/eam/repair")
public class AssetRepairProjectLinkController extends BaseController
{
    @Autowired
    private IRepairProjectLinkService projectLinkService;

    /**
     * 补关联/改关联（CAS + 留痕同事务）
     */
    @PreAuthorize("@ss.hasAnyPermi('eam:repair:project:bind,eam:repair:project:rebind')")
    @Log(title = "维修工单项目关联", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/project")
    public AjaxResult changeProject(@PathVariable Long id,
            @Valid @RequestBody RepairProjectLinkRequest request)
    {
        String changeType = projectLinkService.changeProject(id, request.getProjectId(),
                request.getChangeReason(), request.getApprovalNo(), getUsername());
        return AjaxResult.success("关联变更完成：" + changeType);
    }

    /**
     * 清空项目关联（UNBIND，原因必填）
     */
    @PreAuthorize("@ss.hasPermi('eam:repair:project:unbind')")
    @Log(title = "维修工单项目关联", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}/project")
    public AjaxResult unbindProject(@PathVariable Long id, @RequestParam("reason") String reason)
    {
        projectLinkService.unbindProject(id, reason, getUsername());
        return AjaxResult.success("已清空项目关联");
    }
}
