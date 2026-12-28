package com.bory.web.controller.production.esop;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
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
import com.bory.mes.production.domain.MesEsopApplicability;
import com.bory.mes.production.service.IEsopApplicabilityService;

/**
 * ESOP 适用规则Controller（§10 权限 mes:esop:rule:*；行链不可变——编辑=revise 新行，无原地条件更新端点）。
 *
 * @author bory
 * @date 2026-12-28
 */
@RestController
@RequestMapping("/mes/esop/rule")
public class MesEsopRuleController extends BaseController
{
    @Autowired
    private IEsopApplicabilityService ruleService;

    /** 分页列表（PageHelper 上限由框架分页参数钳制） */
    @PreAuthorize("@ss.hasPermi('mes:esop:rule:list')")
    @GetMapping("/list")
    public TableDataInfo list(MesEsopApplicability query)
    {
        return getDataTable(ruleService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:rule:query')")
    @GetMapping("/{ruleId}")
    public AjaxResult getInfo(@PathVariable Long ruleId)
    {
        return success(ruleService.selectById(ruleId));
    }

    /** 新建（发号 ESOP_RULE，DRAFT） */
    @PreAuthorize("@ss.hasPermi('mes:esop:rule:add')")
    @RepeatSubmit
    @Log(title = "ESOP适用规则", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody MesEsopApplicability rule)
    {
        return success(ruleService.create(rule));
    }

    /** 修订=新行 supersede（行链不可变；禁改已发布行条件字段） */
    @PreAuthorize("@ss.hasPermi('mes:esop:rule:edit')")
    @RepeatSubmit
    @Log(title = "ESOP适用规则修订", businessType = BusinessType.UPDATE)
    @PutMapping("/{baseRuleId}")
    public AjaxResult revise(@PathVariable Long baseRuleId, @RequestBody MesEsopApplicability changes)
    {
        return success(ruleService.revise(baseRuleId, changes));
    }

    /** 发布前静态预检（首期 OBSERVE：仅阻断级阻止发布） */
    @PreAuthorize("@ss.hasPermi('mes:esop:rule:check')")
    @PostMapping("/{ruleId}/check")
    public AjaxResult check(@PathVariable Long ruleId)
    {
        return success(ruleService.check(ruleId));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:rule:publish')")
    @RepeatSubmit
    @Log(title = "ESOP适用规则发布", businessType = BusinessType.UPDATE)
    @PostMapping("/{ruleId}/publish")
    public AjaxResult publish(@PathVariable Long ruleId)
    {
        return toAjax(ruleService.publish(ruleId));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:rule:disable')")
    @Log(title = "ESOP适用规则停用", businessType = BusinessType.UPDATE)
    @PostMapping("/{ruleId}/disable")
    public AjaxResult disable(@PathVariable Long ruleId)
    {
        return toAjax(ruleService.disable(ruleId));
    }

    /** 行链版本历史（同编码全版本） */
    @PreAuthorize("@ss.hasPermi('mes:esop:rule:version')")
    @GetMapping("/versions")
    public AjaxResult versions(@RequestParam String applicabilityCode)
    {
        return success(ruleService.versions(applicabilityCode));
    }

    /** 行链版本历史（FE-02 §八契约路径 GET /mes/esop/rule/{code}/versions，与 ?applicabilityCode= 等价只读） */
    @PreAuthorize("@ss.hasPermi('mes:esop:rule:version')")
    @GetMapping("/{applicabilityCode}/versions")
    public AjaxResult versionsByCode(@PathVariable String applicabilityCode)
    {
        return success(ruleService.versions(applicabilityCode));
    }

    /** 规则历史命中（match_item_rule 追加引用，解释不重查当前规则 M12） */
    @PreAuthorize("@ss.hasPermi('mes:esop:rule:query')")
    @GetMapping("/{ruleId}/hits")
    public AjaxResult hits(@PathVariable Long ruleId)
    {
        return success(ruleService.hits(ruleId));
    }
}
