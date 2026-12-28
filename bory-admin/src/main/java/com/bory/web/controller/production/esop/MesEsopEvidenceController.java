package com.bory.web.controller.production.esop;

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
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.mes.production.domain.dto.EsopEvidenceRegisterDTO;
import com.bory.mes.production.service.IEsopEvidenceService;

/**
 * ESOP 证据Controller（§3.2.7 五要素登记 + 主管复核 + 作废；上传权限与复核权限分权）。
 *
 * @author bory
 * @date 2026-12-28
 */
@RestController
@RequestMapping("/mes/esop/evidence")
public class MesEsopEvidenceController extends BaseController
{
    @Autowired
    private IEsopEvidenceService evidenceService;

    /** 登记证据（file_id 引用 DMS；绑定失败置 FAILED 提示重采，不留孤儿 A03-30/FE-G45） */
    @PreAuthorize("@ss.hasPermi('mes:esop:evidence:upload')")
    @RepeatSubmit
    @Log(title = "ESOP证据登记", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult register(@RequestBody EsopEvidenceRegisterDTO dto)
    {
        return success(evidenceService.register(dto));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:evidence:review')")
    @Log(title = "ESOP证据复核", businessType = BusinessType.UPDATE)
    @PostMapping("/{evidenceId}/review")
    public AjaxResult review(@PathVariable Long evidenceId, @RequestParam String reviewStatus,
            @RequestParam(required = false) String comment)
    {
        return toAjax(evidenceService.review(evidenceId, reviewStatus, comment));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:evidence:review')")
    @Log(title = "ESOP证据作废", businessType = BusinessType.UPDATE)
    @PostMapping("/{evidenceId}/void")
    public AjaxResult voidEvidence(@PathVariable Long evidenceId, @RequestParam String reason)
    {
        return toAjax(evidenceService.voidEvidence(evidenceId, reason));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:execution:list') or @ss.hasPermi('mes:esop:replay:query')")
    @GetMapping("/execution/{executionId}")
    public AjaxResult listByExecution(@PathVariable Long executionId)
    {
        return success(evidenceService.listByExecution(executionId));
    }
}
