package com.bory.web.controller.gad.base;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.base.sequence.constants.CodeSequencePermissions;
import com.bory.gad.base.sequence.dto.CodeSequenceCreateRequest;
import com.bory.gad.base.sequence.dto.CodeSequenceNextRequest;
import com.bory.gad.base.sequence.dto.CodeSequenceQuery;
import com.bory.gad.base.sequence.dto.CodeSequenceUpdateRequest;
import com.bory.gad.base.sequence.service.ICodeSequenceService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GAD-01 公共编码流水接口（批次 01 公共基础表 / 批次 10 后端落地）。
 *
 * <p>流水按 (sequenceKey, sequenceScope) 维护；生成下一编码走事务行锁，只增不减、不回收。
 */
@RestController
@RequestMapping("/gad/base/code-sequence")
public class GadCodeSequenceController extends BaseController {

    private final ICodeSequenceService codeSequenceService;

    public GadCodeSequenceController(ICodeSequenceService codeSequenceService) {
        this.codeSequenceService = codeSequenceService;
    }

    @PreAuthorize("@ss.hasPermi('" + CodeSequencePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CodeSequenceQuery query) {
        return getDataTable(codeSequenceService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CodeSequencePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id) {
        return AjaxResult.success(codeSequenceService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + CodeSequencePermissions.ADD + "')")
    @Log(title = "GAD编码流水新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CodeSequenceCreateRequest request) {
        return AjaxResult.success(codeSequenceService.create(request));
    }

    @PreAuthorize("@ss.hasPermi('" + CodeSequencePermissions.EDIT + "')")
    @Log(title = "GAD编码流水修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody CodeSequenceUpdateRequest request) {
        return AjaxResult.success(codeSequenceService.update(id, request));
    }

    @PreAuthorize("@ss.hasPermi('" + CodeSequencePermissions.NEXT + "')")
    @Log(title = "GAD业务编码生成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/next")
    public AjaxResult next(@RequestBody CodeSequenceNextRequest request) {
        return AjaxResult.success(codeSequenceService.next(request));
    }
}
