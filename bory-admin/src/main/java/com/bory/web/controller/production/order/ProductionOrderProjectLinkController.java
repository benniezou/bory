package com.bory.web.controller.production.order;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.mes.production.domain.dto.ProjectLinkChangeRequest;
import com.bory.mes.production.service.IProductionOrderProjectLinkService;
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
 * 生产工单项目关联Controller（project_id 下沉方案 A，D08 端点）。
 * <p>
 * PUT 同时承载补关联（NULL→A，bind）与改关联（A→B，rebind）：入口按两个权限码任一放行，
 * 服务端按当前关联分类后以细粒度权限码二次收口（只持 bind 者无法改历史归属）。
 * REBIND 触发子工单树同批受控变更（PM-G65）。DELETE 清空关联，子单不联动。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@RestController
@RequestMapping("/production/order")
public class ProductionOrderProjectLinkController extends BaseController
{
    @Autowired
    private IProductionOrderProjectLinkService projectLinkService;

    /**
     * 补关联/改关联（CAS + bus_project_link_change 同事务留痕；REBIND 级联子树）
     */
    @PreAuthorize("@ss.hasAnyPermi('production:order:project:bind,production:order:project:rebind')")
    @Log(title = "生产工单项目关联", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/project")
    public AjaxResult changeProject(@PathVariable Long id,
            @Valid @RequestBody ProjectLinkChangeRequest request)
    {
        String changeType = projectLinkService.changeProject(id, request.getProjectId(),
                request.getChangeReason(), request.getApprovalNo(), getUsername());
        return AjaxResult.success("关联变更完成：" + changeType);
    }

    /**
     * 清空项目关联（UNBIND，原因必填）
     */
    @PreAuthorize("@ss.hasPermi('production:order:project:unbind')")
    @Log(title = "生产工单项目关联", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}/project")
    public AjaxResult unbindProject(@PathVariable Long id, @RequestParam("reason") String reason)
    {
        projectLinkService.unbindProject(id, reason, getUsername());
        return AjaxResult.success("已清空项目关联");
    }
}
