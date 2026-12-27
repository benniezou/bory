package com.bory.sop.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.SecurityUtils;
import com.bory.sop.domain.SopPrintIssue;
import com.bory.sop.domain.dto.SopPrintIssueRequest;
import com.bory.sop.domain.dto.SopPrintRecoverRequest;
import com.bory.sop.service.ISopPrintService;

/**
 * 受控打印台账（§3.1.14/§10.1）：唯一权限串 sop:print:issue（PM-68B §八）。
 */
@RestController
@RequestMapping("/sop/print")
public class SopPrintController extends BaseController
{
    private final ISopPrintService printService;

    public SopPrintController(ISopPrintService printService)
    {
        this.printService = printService;
    }

    @PreAuthorize("@ss.hasPermi('sop:print:issue')")
    @GetMapping("/list")
    public TableDataInfo list(SopPrintIssue query,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize)
    {
        IPage<SopPrintIssue> page = printService.page(query, pageNum, pageSize);
        TableDataInfo table = new TableDataInfo(page.getRecords(), page.getTotal());
        table.setCode(200);
        table.setMsg("查询成功");
        return table;
    }

    @PreAuthorize("@ss.hasPermi('sop:print:issue')")
    @Log(title = "SOP受控打印发放", businessType = BusinessType.INSERT)
    @PostMapping("/issue")
    public AjaxResult issue(@RequestBody SopPrintIssueRequest request)
    {
        return AjaxResult.success(printService.issue(request, SecurityUtils.getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('sop:print:issue')")
    @Log(title = "SOP受控打印回收", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/recover")
    public AjaxResult recover(@PathVariable("id") Long id, @RequestBody SopPrintRecoverRequest request)
    {
        printService.recover(id, request, SecurityUtils.getUserId());
        return AjaxResult.success();
    }
}
