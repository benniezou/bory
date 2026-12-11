package com.bory.web.controller.fms.gl;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.fms.domain.FmGlVoucherTemplate;
import com.bory.fms.domain.dto.VoucherTemplateSaveRequest;
import com.bory.fms.service.IFmVoucherTemplateService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 凭证模板 */
@RestController
@RequestMapping("/fms/gl/template")
public class FmVoucherTemplateController extends BaseController
{
    private final IFmVoucherTemplateService templateService;

    public FmVoucherTemplateController(IFmVoucherTemplateService templateService)
    {
        this.templateService = templateService;
    }

    @PreAuthorize("@ss.hasPermi('fms:template:list')")
    @GetMapping("/list")
    public TableDataInfo list(FmGlVoucherTemplate query)
    {
        return getDataTable(templateService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('fms:template:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(templateService.selectDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('fms:template:add')")
    @Log(title = "凭证模板", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody VoucherTemplateSaveRequest request)
    {
        return success(templateService.create(request));
    }

    @PreAuthorize("@ss.hasPermi('fms:template:edit')")
    @Log(title = "凭证模板", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody VoucherTemplateSaveRequest request)
    {
        templateService.update(request);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:template:remove')")
    @Log(title = "凭证模板", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        templateService.delete(id);
        return success();
    }
}
