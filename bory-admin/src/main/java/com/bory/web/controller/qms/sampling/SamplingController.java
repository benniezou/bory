package com.bory.web.controller.qms.sampling;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Autowired;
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

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.qms.sampling.domain.dto.SamplingSaveDTO;
import com.bory.qms.sampling.domain.SamplingPlan;
import com.bory.qms.sampling.service.ISamplingPlanService;

import jakarta.validation.Valid;

/**
 * 抽样方案Controller（版本化；发布后不可变）
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/qms/sampling")
public class SamplingController extends BaseController
{
    @Autowired
    private ISamplingPlanService samplingPlanService;

    @PreAuthorize("@ss.hasPermi('qms:sampling:list')")
    @GetMapping("/list")
    public TableDataInfo list(SamplingPlan query)
    {
        return getDataTable(samplingPlanService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('qms:sampling:list')")
    @GetMapping("/published")
    public AjaxResult published()
    {
        return success(samplingPlanService.selectPublished());
    }

    @PreAuthorize("@ss.hasPermi('qms:sampling:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(samplingPlanService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('qms:sampling:add')")
    @Log(title = "抽样方案", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody SamplingSaveDTO dto)
    {
        return success(samplingPlanService.create(dto.getPlan(), dto.getRules(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('qms:sampling:edit')")
    @Log(title = "抽样方案", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public AjaxResult edit(@PathVariable Long id, @Valid @RequestBody SamplingSaveDTO dto)
    {
        dto.getPlan().setId(id);
        samplingPlanService.update(dto.getPlan(), dto.getRules(), getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:sampling:remove')")
    @Log(title = "抽样方案", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        samplingPlanService.delete(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:sampling:publish')")
    @Log(title = "抽样方案", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/publish")
    public AjaxResult publish(@PathVariable Long id)
    {
        samplingPlanService.publish(id, getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:sampling:edit')")
    @Log(title = "抽样方案", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/obsolete")
    public AjaxResult obsolete(@PathVariable Long id)
    {
        samplingPlanService.obsolete(id, getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:sampling:edit')")
    @Log(title = "抽样方案", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/new-version")
    public AjaxResult newVersion(@PathVariable Long id)
    {
        return success(samplingPlanService.createNewVersion(id, getUserId()));
    }

    /**
     * 抽样预览（按批量试算样本数/Ac/Re）
     */
    @PreAuthorize("@ss.hasPermi('qms:sampling:query')")
    @GetMapping("/{id}/preview")
    public AjaxResult preview(@PathVariable Long id, @RequestParam BigDecimal lotQty)
    {
        return success(samplingPlanService.preview(id, lotQty));
    }
}
