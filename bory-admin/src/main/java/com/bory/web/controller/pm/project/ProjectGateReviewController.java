package com.bory.web.controller.pm.project;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.ProjectGateReview;
import com.bory.pm.domain.dto.GateReviewSaveDTO;
import com.bory.pm.service.IProjectGateReviewService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 项目阶段评审Controller
 * <p>
 * 库内没有 pm:gate:* 权限种子，按裁定复用项目查询/编辑权限。
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/gate")
public class ProjectGateReviewController extends BaseController
{
    private final IProjectGateReviewService gateReviewService;

    public ProjectGateReviewController(IProjectGateReviewService gateReviewService)
    {
        this.gateReviewService = gateReviewService;
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/list")
    public TableDataInfo list(ProjectGateReview query)
    {
        return getDataTable(gateReviewService.pageReviews(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/project/{projectId}")
    public AjaxResult listByProject(@PathVariable Long projectId)
    {
        return success(gateReviewService.listProjectReviews(projectId));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/phase/{phaseId}")
    public AjaxResult listByPhase(@PathVariable Long phaseId)
    {
        return success(gateReviewService.listPhaseReviews(phaseId));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(gateReviewService.getReviewById(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "阶段评审", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult submit(@Valid @RequestBody GateReviewSaveDTO dto)
    {
        Long id = gateReviewService.submitReview(dto);
        return AjaxResult.success("提交成功", String.valueOf(id));
    }
}
