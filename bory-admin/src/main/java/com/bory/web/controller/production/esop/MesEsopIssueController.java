package com.bory.web.controller.production.esop;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.mes.production.domain.MesEsopIssue;
import com.bory.mes.production.domain.dto.EsopIssueDTO;
import com.bory.mes.production.service.IEsopIssueService;

/**
 * ESOP 异常中心Controller（§3.2.9 两层结构；§10 权限 mes:esop:exception:*；
 * 复核与关闭分权在 service 侧硬校验——处理人≠复核人、fixed_version_id 硬前置）。
 *
 * @author bory
 * @date 2026-12-28
 */
@RestController
@RequestMapping("/mes/esop/exception")
public class MesEsopIssueController extends BaseController
{
    @Autowired
    private IEsopIssueService issueService;

    @PreAuthorize("@ss.hasPermi('mes:esop:exception:list') or @ss.hasPermi('mes:esop:replay:query') or @ss.hasPermi('mes:esop:dashboard:query')")
    @GetMapping("/list")
    public TableDataInfo list(MesEsopIssue query)
    {
        return getDataTable(issueService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:exception:list') or @ss.hasPermi('mes:esop:replay:query')")
    @GetMapping("/{issueId}")
    public AjaxResult getInfo(@PathVariable Long issueId)
    {
        return success(issueService.selectById(issueId));
    }

    /**
     * 处置时间线（FE-T51 历史追溯）。多轮历史无状态日志载体（FE-G47/G63，26 表冻结外不建表），
     * 本端点从实体留痕字段单轮重建；重开/复核驳回等多轮细节见 VO 注释。
     */
    @PreAuthorize("@ss.hasPermi('mes:esop:exception:list') or @ss.hasPermi('mes:esop:replay:query')")
    @GetMapping("/{issueId}/history")
    public AjaxResult history(@PathVariable Long issueId)
    {
        return success(issueService.history(issueId));
    }

    /**
     * CanResume 四项核验（§八公式/FE-T49；只读不写状态，放行动作仍走 /reopen+resume 权限）。
     * 无载体项 pass=null 如实返回（FE-G49），前端不得仅凭本视图自动放行。
     */
    @PreAuthorize("@ss.hasPermi('mes:esop:exception:resume')")
    @PostMapping("/{issueId}/resume-check")
    public AjaxResult resumeCheck(@PathVariable Long issueId)
    {
        return success(issueService.resumeCheck(issueId));
    }

    /** 登记（同源活行判重；发号 ESOP_ISSUE） */
    @PreAuthorize("@ss.hasPermi('mes:esop:exception:add')")
    @RepeatSubmit
    @Log(title = "ESOP异常登记", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody EsopIssueDTO dto)
    {
        return success(issueService.register(dto));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:exception:assign')")
    @Log(title = "ESOP异常指派", businessType = BusinessType.UPDATE)
    @PostMapping("/assign")
    public AjaxResult assign(@RequestBody EsopIssueDTO dto)
    {
        return toAjax(issueService.assign(dto));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:exception:process')")
    @Log(title = "ESOP异常处理", businessType = BusinessType.UPDATE)
    @PostMapping("/process")
    public AjaxResult process(@RequestBody EsopIssueDTO dto)
    {
        return toAjax(issueService.process(dto));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:exception:review')")
    @Log(title = "ESOP异常复核", businessType = BusinessType.UPDATE)
    @PostMapping("/review")
    public AjaxResult review(@RequestBody EsopIssueDTO dto)
    {
        return toAjax(issueService.review(dto));
    }

    /** 关闭（缺省 FIXED：fixedVersionId 硬前置；closeDecision=REJECTED 无效关闭：免版本、closeReason 必填，U02/U03） */
    @PreAuthorize("@ss.hasPermi('mes:esop:exception:close')")
    @Log(title = "ESOP异常关闭", businessType = BusinessType.UPDATE)
    @PostMapping("/close")
    public AjaxResult close(@RequestBody EsopIssueDTO dto)
    {
        return toAjax(issueService.close(dto));
    }

    /** 恢复/重开（resume：L1/L2 阻断解除复核 + 已关闭重开走同一端点） */
    @PreAuthorize("@ss.hasPermi('mes:esop:exception:resume')")
    @Log(title = "ESOP异常重开", businessType = BusinessType.UPDATE)
    @PostMapping("/reopen")
    public AjaxResult reopen(@RequestBody EsopIssueDTO dto)
    {
        return toAjax(issueService.reopen(dto));
    }
}
