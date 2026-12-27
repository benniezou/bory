package com.bory.web.controller.qms.inspection;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.qms.inspection.domain.dto.TaskProjectInheritRequest;
import com.bory.qms.inspection.domain.dto.TaskProjectLinkRequest;
import com.bory.qms.inspection.service.IInspectionTaskProjectLinkService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 检验任务项目关联Controller（project_id 下沉方案 A，D08 端点）。
 * <p>
 * PUT 承载补关联/改关联（细粒度权限服务端二次收口）；POST /inherit 是唯一的
 * SYSTEM 继承入口，继承源只认 productionOrderId 上游（PM-G67，不取 sourceId）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@RestController
@RequestMapping("/qms/task")
public class TaskProjectLinkController extends BaseController
{
    @Autowired
    private IInspectionTaskProjectLinkService projectLinkService;

    /**
     * 补关联/改关联（CAS + 留痕同事务）
     */
    @PreAuthorize("@ss.hasAnyPermi('qms:task:project:bind,qms:task:project:rebind')")
    @Log(title = "检验任务项目关联", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/project")
    public AjaxResult changeProject(@PathVariable Long id,
            @Valid @RequestBody TaskProjectLinkRequest request)
    {
        String changeType = projectLinkService.changeProject(id, request.getProjectId(),
                request.getChangeReason(), request.getApprovalNo(), getUsername());
        return AjaxResult.success("关联变更完成：" + changeType);
    }

    /**
     * 清空项目关联（UNBIND，原因必填）
     */
    @PreAuthorize("@ss.hasPermi('qms:task:project:unbind')")
    @Log(title = "检验任务项目关联", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}/project")
    public AjaxResult unbindProject(@PathVariable Long id, @RequestParam("reason") String reason)
    {
        projectLinkService.unbindProject(id, reason, getUsername());
        return AjaxResult.success("已清空项目关联");
    }

    /**
     * 显式继承上游生产工单项目关联（source=SYSTEM 落留痕）
     */
    @PreAuthorize("@ss.hasPermi('qms:task:project:bind')")
    @Log(title = "检验任务项目关联", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/project/inherit")
    public AjaxResult inheritProject(@PathVariable Long id,
            @Valid @RequestBody TaskProjectInheritRequest request)
    {
        String changeType = projectLinkService.inheritFromProductionOrder(id,
                request.getChangeReason(), getUsername());
        return AjaxResult.success("继承完成：" + changeType);
    }
}
