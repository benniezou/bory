package com.bory.web.controller.qms;

import org.springframework.beans.factory.annotation.Autowired;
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

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.qms.domain.QmPatrolRule;
import com.bory.qms.domain.QmPatrolSchedule;
import com.bory.qms.domain.dto.QmsDtos.PatrolGenerateDTO;
import com.bory.qms.service.IPatrolSchedulerService;

import jakarta.validation.Valid;

/**
 * 定时巡检Controller（规则 / 排程 / 派发）
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/qms/patrol")
public class QmsPatrolController extends BaseController
{
    @Autowired
    private IPatrolSchedulerService patrolSchedulerService;

    @PreAuthorize("@ss.hasPermi('qms:patrol:list')")
    @GetMapping("/rule/list")
    public TableDataInfo ruleList(QmPatrolRule query)
    {
        return getDataTable(patrolSchedulerService.selectRulePage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('qms:patrol:list')")
    @GetMapping("/rule/options")
    public AjaxResult ruleOptions()
    {
        return success(patrolSchedulerService.selectEnabledRules());
    }

    @PreAuthorize("@ss.hasPermi('qms:patrol:query')")
    @GetMapping("/rule/{id}")
    public AjaxResult ruleInfo(@PathVariable Long id)
    {
        return success(patrolSchedulerService.getRule(id));
    }

    @PreAuthorize("@ss.hasPermi('qms:patrol:add')")
    @Log(title = "巡检规则", businessType = BusinessType.INSERT)
    @PostMapping("/rule")
    public AjaxResult addRule(@Valid @RequestBody QmPatrolRule rule)
    {
        return success(patrolSchedulerService.createRule(rule, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('qms:patrol:edit')")
    @Log(title = "巡检规则", businessType = BusinessType.UPDATE)
    @PutMapping("/rule")
    public AjaxResult editRule(@Valid @RequestBody QmPatrolRule rule)
    {
        patrolSchedulerService.updateRule(rule, getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:patrol:remove')")
    @Log(title = "巡检规则", businessType = BusinessType.DELETE)
    @DeleteMapping("/rule/{id}")
    public AjaxResult removeRule(@PathVariable Long id)
    {
        patrolSchedulerService.deleteRule(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:patrol:list')")
    @GetMapping("/schedule/list")
    public TableDataInfo scheduleList(QmPatrolSchedule query)
    {
        return getDataTable(patrolSchedulerService.selectSchedulePage(startPage(), query));
    }

    /**
     * 幂等生成排程窗口
     */
    @PreAuthorize("@ss.hasPermi('qms:patrol:edit')")
    @Log(title = "巡检排程", businessType = BusinessType.INSERT)
    @PostMapping("/schedule/generate")
    public AjaxResult generate(@Valid @RequestBody PatrolGenerateDTO dto)
    {
        return success(patrolSchedulerService.generateSchedules(dto, getUserId()));
    }

    /**
     * 派发到期排程（可由定时任务调用）
     */
    @PreAuthorize("@ss.hasPermi('qms:patrol:edit')")
    @Log(title = "巡检排程", businessType = BusinessType.UPDATE)
    @PostMapping("/schedule/dispatch-due")
    public AjaxResult dispatchDue()
    {
        return success(patrolSchedulerService.dispatchDue(getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('qms:patrol:edit')")
    @Log(title = "巡检排程", businessType = BusinessType.UPDATE)
    @PostMapping("/schedule/{id}/skip")
    public AjaxResult skip(@PathVariable Long id, @RequestParam String reason)
    {
        patrolSchedulerService.skipSchedule(id, reason, getUserId());
        return success();
    }
}
