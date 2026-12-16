package com.bory.web.controller.outsource.order;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.outsource.domain.OsMaterialIssue;
import com.bory.outsource.domain.dto.OsIssueSaveDTO;
import com.bory.outsource.service.IOutsourceIssueService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 委外发料 Controller：本层只做权限、分页与操作人透传。
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/outsource/issues")
public class OutsourceIssueController extends BaseController
{
    @Autowired
    private IOutsourceIssueService issueService;

    /**
     * 发料单分页列表
     */
    @PreAuthorize("@ss.hasPermi('outsource:issue:list')")
    @GetMapping("/list")
    public TableDataInfo list(OsMaterialIssue query)
    {
        return getDataTable(issueService.selectIssuePage(startPage(), query));
    }

    /**
     * 发料单详情
     */
    @PreAuthorize("@ss.hasPermi('outsource:issue:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(issueService.selectIssueDetail(id));
    }

    /**
     * 建单（可多行）
     */
    @PreAuthorize("@ss.hasPermi('outsource:issue:add')")
    @Log(title = "委外发料", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody OsIssueSaveDTO dto)
    {
        return success(issueService.saveIssue(dto, getUsername()));
    }

    /**
     * 修改草稿
     */
    @PreAuthorize("@ss.hasPermi('outsource:issue:edit')")
    @Log(title = "委外发料", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public AjaxResult edit(@PathVariable Long id, @Valid @RequestBody OsIssueSaveDTO dto)
    {
        dto.setId(id);
        return success(issueService.saveIssue(dto, getUsername()));
    }

    /**
     * 删除草稿
     */
    @PreAuthorize("@ss.hasPermi('outsource:issue:remove')")
    @Log(title = "委外发料", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        issueService.removeIssue(id, getUsername());
        return success();
    }

    /**
     * 确认出库
     */
    @PreAuthorize("@ss.hasPermi('outsource:issue:confirm')")
    @Log(title = "委外发料", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable Long id)
    {
        issueService.confirmIssue(id, getUsername());
        return success();
    }
}
