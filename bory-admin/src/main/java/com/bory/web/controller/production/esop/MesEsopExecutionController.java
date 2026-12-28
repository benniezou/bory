package com.bory.web.controller.production.esop;

import java.util.List;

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
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.MesEsopExecution;
import com.bory.mes.production.domain.MesEsopExecutionStep;
import com.bory.mes.production.domain.dto.EsopStepSubmitDTO;
import com.bory.mes.production.service.IEsopExecutionService;
import com.bory.mes.production.service.esop.EsopConstants;

/**
 * ESOP 执行Controller（§3.2.5/§10；执行挂 report_id+operation_seq，只读报工，绝不回写产量——铁律四）。
 * <p>
 * WARN_ACK/SKIP 授权端点与提交端点分权（execution:submit vs execution:ack-authorize，专业归口 Z11 同思路）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@RestController
@RequestMapping("/mes/esop/execution")
public class MesEsopExecutionController extends BaseController
{
    @Autowired
    private IEsopExecutionService executionService;

    /** 从选中候选开执行（步骤按版本快照冻结；uk match_item+employee 幂等） */
    @PreAuthorize("@ss.hasPermi('mes:esop:execution:submit')")
    @RepeatSubmit
    @Log(title = "ESOP开执行", businessType = BusinessType.INSERT)
    @PostMapping("/open")
    public AjaxResult open(@RequestParam Long matchItemId, @RequestParam Long employeeId)
    {
        return success(executionService.open(matchItemId, employeeId));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:execution:list') or @ss.hasPermi('mes:esop:replay:query')")
    @GetMapping("/{executionId}")
    public AjaxResult getInfo(@PathVariable Long executionId)
    {
        return success(executionService.progress(executionId));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:execution:list') or @ss.hasPermi('mes:esop:replay:query') or @ss.hasPermi('mes:esop:dashboard:query')")
    @GetMapping("/list")
    public TableDataInfo list(MesEsopExecution query)
    {
        return getDataTable(executionService.selectPage(startPage(), query));
    }

    /** 步骤提交（追加明细+最终裁决；仅常规结果 PASS/PARTIAL/FAIL 与 START） */
    @PreAuthorize("@ss.hasPermi('mes:esop:execution:submit')")
    @Log(title = "ESOP步骤提交", businessType = BusinessType.INSERT)
    @PostMapping("/step/submit")
    public AjaxResult submitStep(@RequestBody EsopStepSubmitDTO submit)
    {
        requireOrdinaryResult(submit);
        return success(executionService.submitStep(submit));
    }

    /** WARN_ACK/SKIP 带原因放行（专业归口授权，安全关键步骤服务端二次拒绝） */
    @PreAuthorize("@ss.hasPermi('mes:esop:execution:ack-authorize')")
    @Log(title = "ESOP步骤授权放行", businessType = BusinessType.INSERT)
    @PostMapping("/step/authorize")
    public AjaxResult authorizeStep(@RequestBody EsopStepSubmitDTO submit)
    {
        if (submit == null)
        {
            throw new ServiceException("请求体缺失");
        }
        return success(executionService.submitStep(submit));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:execution:list') or @ss.hasPermi('mes:esop:replay:query')")
    @GetMapping("/{executionId}/steps")
    public AjaxResult steps(@PathVariable Long executionId)
    {
        List<MesEsopExecutionStep> steps = executionService.listSteps(executionId);
        return success(steps);
    }

    /**
     * 步骤追加式提交明细时间线（FE-07 K01/H04：一步全部提交按时间升序回读，原始值不覆盖；
     * 步骤不属于该执行即拒绝）。只读，复用 execution:list / replay:query 权限。
     */
    @PreAuthorize("@ss.hasPermi('mes:esop:execution:list') or @ss.hasPermi('mes:esop:replay:query')")
    @GetMapping("/{executionId}/steps/{stepId}/submits")
    public AjaxResult stepSubmits(@PathVariable Long executionId, @PathVariable Long stepId)
    {
        return success(executionService.listStepSubmits(executionId, stepId));
    }

    /** 完成判定（必需步骤全完成 + 安全关键正交否决通过） */
    @PreAuthorize("@ss.hasPermi('mes:esop:execution:submit')")
    @Log(title = "ESOP执行完成", businessType = BusinessType.UPDATE)
    @PostMapping("/{executionId}/finish")
    public AjaxResult finish(@PathVariable Long executionId)
    {
        return success(executionService.finish(executionId));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:execution:ack-authorize')")
    @Log(title = "ESOP执行挂起", businessType = BusinessType.UPDATE)
    @PostMapping("/{executionId}/suspend")
    public AjaxResult suspend(@PathVariable Long executionId, @RequestParam(required = false) String reason)
    {
        return toAjax(executionService.suspend(executionId, reason));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:execution:submit')")
    @Log(title = "ESOP执行恢复", businessType = BusinessType.UPDATE)
    @PostMapping("/{executionId}/resume")
    public AjaxResult resume(@PathVariable Long executionId)
    {
        return toAjax(executionService.resume(executionId));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:execution:ack-authorize')")
    @Log(title = "ESOP执行终止", businessType = BusinessType.UPDATE)
    @PostMapping("/{executionId}/abort")
    public AjaxResult abort(@PathVariable Long executionId, @RequestParam(required = false) String reason)
    {
        return toAjax(executionService.abort(executionId, reason));
    }

    /** 提交端点不接受授权类结果（分权：WARN_ACK/SKIP 必须走 authorize） */
    private static void requireOrdinaryResult(EsopStepSubmitDTO submit)
    {
        if (submit == null)
        {
            throw new ServiceException("请求体缺失");
        }
        String r = submit.getResultStatus() == null ? "" : submit.getResultStatus().trim().toUpperCase();
        if (EsopConstants.RESULT_WARN_ACK.equals(r) || EsopConstants.RESULT_SKIPPED.equals(r)
                || "SKIP".equals(submit.getAction()))
        {
            throw new ServiceException("WARN_ACK/SKIP 需走授权端点 /step/authorize（execution:ack-authorize 分权）");
        }
    }
}
