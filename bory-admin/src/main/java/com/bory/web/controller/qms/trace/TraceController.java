package com.bory.web.controller.qms.trace;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.qms.trace.service.IQualityTraceService;

/**
 * 质量追溯Controller
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/qms/trace")
public class TraceController extends BaseController
{
    @Autowired
    private IQualityTraceService traceService;

    /**
     * 按批次追溯（检验任务/NCR/冻结/跨业务链接）
     */
    @PreAuthorize("@ss.hasPermi('qms:trace:query')")
    @GetMapping("/batch/{batchNo}")
    public AjaxResult traceBatch(@PathVariable String batchNo)
    {
        return success(traceService.traceByBatch(batchNo));
    }

    /**
     * 按业务对象追溯（一阶链路 + NCR 关联冻结）
     */
    @PreAuthorize("@ss.hasPermi('qms:trace:query')")
    @GetMapping("/business")
    public AjaxResult traceBusiness(@RequestParam String businessType, @RequestParam Long businessId)
    {
        return success(traceService.traceByBusiness(businessType, businessId));
    }
}
