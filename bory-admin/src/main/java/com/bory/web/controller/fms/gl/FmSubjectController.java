package com.bory.web.controller.fms.gl;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.fms.domain.FmGlSubject;
import com.bory.fms.domain.dto.SubjectAuxRuleSaveRequest;
import com.bory.fms.service.IFmSubjectService;
import jakarta.validation.Valid;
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

/** 会计科目 */
@RestController
@RequestMapping("/fms/gl/subject")
public class FmSubjectController extends BaseController
{
    private final IFmSubjectService subjectService;

    public FmSubjectController(IFmSubjectService subjectService)
    {
        this.subjectService = subjectService;
    }

    @PreAuthorize("@ss.hasPermi('fms:subject:list')")
    @GetMapping("/tree")
    public AjaxResult tree(@RequestParam(defaultValue = "true") boolean enabledOnly)
    {
        return success(subjectService.selectTree(enabledOnly));
    }

    @PreAuthorize("@ss.hasPermi('fms:subject:list')")
    @GetMapping("/list")
    public AjaxResult list(@RequestParam(defaultValue = "false") boolean enabledOnly)
    {
        return success(subjectService.selectAll(enabledOnly));
    }

    @PreAuthorize("@ss.hasPermi('fms:subject:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(subjectService.selectById(id));
    }

    @PreAuthorize("@ss.hasPermi('fms:subject:add')")
    @Log(title = "会计科目", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody FmGlSubject subject)
    {
        return success(subjectService.create(subject));
    }

    @PreAuthorize("@ss.hasPermi('fms:subject:edit')")
    @Log(title = "会计科目", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody FmGlSubject subject)
    {
        subjectService.update(subject);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:subject:edit')")
    @Log(title = "会计科目", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/enabled/{enabled}")
    public AjaxResult changeEnabled(@PathVariable Long id, @PathVariable Integer enabled)
    {
        subjectService.updateEnabled(id, enabled);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:subject:remove')")
    @Log(title = "会计科目", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        subjectService.delete(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:subject:query')")
    @GetMapping("/{id}/aux-rules")
    public AjaxResult auxRules(@PathVariable Long id)
    {
        return success(subjectService.selectAuxRules(id));
    }

    @PreAuthorize("@ss.hasPermi('fms:subject:edit')")
    @Log(title = "科目辅助核算规则", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/aux-rules")
    public AjaxResult saveAuxRules(@PathVariable Long id, @Valid @RequestBody SubjectAuxRuleSaveRequest request)
    {
        subjectService.saveAuxRules(id, request == null ? null : request.getRules());
        return success();
    }
}
