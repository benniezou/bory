package com.bory.web.controller.pm.project;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.PmProjectIssue;
import com.bory.pm.domain.dto.PmIssueSaveDTO;
import com.bory.pm.domain.dto.PmIssueStatusDTO;
import com.bory.pm.service.IPmProjectIssueService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 项目问题Controller
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/issue")
public class PmProjectIssueController extends BaseController
{
    private final IPmProjectIssueService issueService;

    public PmProjectIssueController(IPmProjectIssueService issueService)
    {
        this.issueService = issueService;
    }

    @PreAuthorize("@ss.hasPermi('pm:issue:list')")
    @GetMapping("/list")
    public TableDataInfo list(PmProjectIssue query)
    {
        return getDataTable(issueService.pageIssues(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('pm:issue:query')")
    @GetMapping("/project/{projectId}")
    public AjaxResult listByProject(@PathVariable Long projectId,
                                    @RequestParam(required = false) String status)
    {
        return success(issueService.listProjectIssues(projectId, status));
    }

    @PreAuthorize("@ss.hasPermi('pm:issue:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(issueService.getIssueById(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:issue:add')")
    @Log(title = "项目问题", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody PmIssueSaveDTO dto)
    {
        Long id = issueService.createIssue(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:issue:edit')")
    @Log(title = "项目问题", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody PmIssueSaveDTO dto)
    {
        return toAjax(issueService.updateIssue(dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:issue:remove')")
    @Log(title = "项目问题", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(issueService.deleteIssues(ids));
    }

    /** 状态流转与关闭共用 pm:issue:close 权限（库内只种了这一条变更权限） */
    @PreAuthorize("@ss.hasPermi('pm:issue:close')")
    @Log(title = "项目问题关闭", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable Long id, @Valid @RequestBody PmIssueStatusDTO dto)
    {
        return toAjax(issueService.changeStatus(id, dto));
    }
}
