package com.bory.web.controller.scm.supplier.source;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.source.dto.ScmSupplierSourceDtos;
import com.bory.scm.supplier.source.service.IScmSupplierSourceRelationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * SCM G03 供应商与生产来源关系接口。
 */
@RestController
@RequestMapping("/scm/supplier/source/rel")
public class ScmSupplierSourceRelationController extends BaseController
{
    private final IScmSupplierSourceRelationService relationService;

    public ScmSupplierSourceRelationController(IScmSupplierSourceRelationService relationService)
    {
        this.relationService = relationService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:source:rel:list')")
    @GetMapping("/list")
    public AjaxResult list(ScmSupplierSourceDtos.RelationQuery query)
    {
        return success(relationService.list(query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:source:rel:query')")
    @GetMapping("/{relId}")
    public AjaxResult getInfo(@PathVariable Long relId)
    {
        return success(relationService.detail(relId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:source:rel:query')")
    @GetMapping("/{relId}/history")
    public AjaxResult listHistory(@PathVariable Long relId)
    {
        return success(relationService.listHistory(relId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:source:rel:add')")
    @RepeatSubmit(interval = 5000, message = "生产来源关系正在保存，请勿重复提交")
    @Log(title = "SCM供应商生产来源关系", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ScmSupplierSourceDtos.RelationSaveRequest request)
    {
        return success(relationService.create(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:source:rel:edit')")
    @RepeatSubmit(interval = 5000, message = "生产来源关系正在保存，请勿重复提交")
    @Log(title = "SCM供应商生产来源关系", businessType = BusinessType.UPDATE)
    @PutMapping("/{relId}")
    public AjaxResult edit(@PathVariable Long relId,
            @Valid @RequestBody ScmSupplierSourceDtos.RelationSaveRequest request)
    {
        return success(relationService.update(relId, request, getUserId()));
    }
}
