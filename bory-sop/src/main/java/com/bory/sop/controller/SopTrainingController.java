package com.bory.sop.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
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
import com.bory.sop.domain.SopTrainingRecord;
import com.bory.sop.service.ISopTrainingService;

/**
 * 培训记录登记与查询（§3.1.13）。§10 未单列培训权限串，登记归口 sop:standard:edit、
 * 查询归口 sop:standard:list（自裁决策，报告注明）；recorded_by/recorded_time 服务端注入。
 */
@RestController
@RequestMapping("/sop/training")
public class SopTrainingController extends BaseController
{
    private final ISopTrainingService trainingService;

    public SopTrainingController(ISopTrainingService trainingService)
    {
        this.trainingService = trainingService;
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:list')")
    @GetMapping("/list")
    public TableDataInfo list(SopTrainingRecord query,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize)
    {
        IPage<SopTrainingRecord> page = trainingService.page(query, pageNum, pageSize);
        TableDataInfo table = new TableDataInfo(page.getRecords(), page.getTotal());
        table.setCode(200);
        table.setMsg("查询成功");
        return table;
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:edit')")
    @Log(title = "SOP培训记录", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult record(@RequestBody SopTrainingRecord record)
    {
        return AjaxResult.success(trainingService.record(record, SecurityUtils.getUserId()));
    }
}
