package com.bory.web.controller.qms.hold;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.qms.hold.domain.QualityHold;
import com.bory.qms.hold.domain.dto.HoldCreateDTO;
import com.bory.qms.hold.domain.dto.HoldReleaseDTO;
import com.bory.qms.hold.service.IQualityHoldService;

import jakarta.validation.Valid;

/**
 * 质量冻结Controller
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/qms/hold")
public class HoldController extends BaseController
{
    @Autowired
    private IQualityHoldService holdService;

    @PreAuthorize("@ss.hasPermi('qms:hold:list')")
    @GetMapping("/list")
    public TableDataInfo list(QualityHold query)
    {
        return getDataTable(holdService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('qms:hold:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(holdService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('qms:hold:add')")
    @Log(title = "质量冻结", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody HoldCreateDTO dto)
    {
        return success(holdService.create(dto, getUserId()));
    }

    /**
     * 释放（部分/全部，记录质量授权人）
     */
    @PreAuthorize("@ss.hasPermi('qms:hold:release')")
    @Log(title = "质量冻结", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/release")
    public AjaxResult release(@PathVariable Long id, @Valid @RequestBody HoldReleaseDTO dto)
    {
        dto.setHoldId(id);
        holdService.release(dto, getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:hold:cancel')")
    @Log(title = "质量冻结", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable Long id, @RequestParam String reason)
    {
        holdService.cancel(id, reason, getUserId());
        return success();
    }
}
