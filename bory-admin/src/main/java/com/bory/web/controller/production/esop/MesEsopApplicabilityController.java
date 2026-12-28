package com.bory.web.controller.production.esop;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.mes.production.service.IEsopApplicabilityService;

/**
 * ESOP 适用关系只读查询（FE-01 §八：GET /mes/esop/applicability?sopId=）。
 * <p>SOP 编辑页只读展示 + 跳转 ESOP 规则管理（X04），SOP 模块不写 MES 表。</p>
 *
 * @author bory
 * @date 2026-12-28
 */
@RestController
@RequestMapping("/mes/esop/applicability")
public class MesEsopApplicabilityController extends BaseController
{
    @Autowired
    private IEsopApplicabilityService applicabilityService;

    @PreAuthorize("@ss.hasPermi('sop:standard:query') or @ss.hasPermi('sop:standard:edit') or @ss.hasPermi('mes:esop:rule:list')")
    @GetMapping
    public AjaxResult listBySop(@RequestParam("sopId") Long sopId)
    {
        return success(applicabilityService.listBySop(sopId));
    }
}
