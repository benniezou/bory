package com.bory.web.controller.system;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.system.domain.SysCodeRule;
import com.bory.system.service.ISysCodeRuleService;

/**
 * 业务编码规则 信息操作处理（方案 §6 的「规则可配置」维护面）
 * <p>
 * 只提供规则行本身的增删改查；取号接口不在这里（走 IBusinessCodeService，由业务模块调用）。
 * 分页严格按参考簇形状：startPage() 的 Page 透传给 Service，响应入参必须是那条链算出的 IPage。
 *
 * @author bory
 */
@RestController
@RequestMapping("/system/coderule")
public class SysCodeRuleController extends BaseController
{
    @Autowired
    private ISysCodeRuleService codeRuleService;

    /**
     * 获取编码规则列表
     */
    @PreAuthorize("@ss.hasPermi('system:coderule:list')")
    @GetMapping("/list")
    public TableDataInfo list(SysCodeRule rule)
    {
        Page<SysCodeRule> page = startPage();
        return getDataTable(codeRuleService.selectCodeRulePage(page, rule));
    }

    /**
     * 根据规则主键获取详细信息
     */
    @PreAuthorize("@ss.hasPermi('system:coderule:query')")
    @GetMapping(value = "/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(codeRuleService.selectCodeRuleById(id));
    }

    /**
     * 新增编码规则
     */
    @PreAuthorize("@ss.hasPermi('system:coderule:add')")
    @Log(title = "编码规则", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody SysCodeRule rule)
    {
        if (!codeRuleService.checkRuleCodeUnique(rule))
        {
            return error("新增规则'" + rule.getRuleCode() + "'失败，规则标识已存在");
        }
        return toAjax(codeRuleService.insertCodeRule(rule));
    }

    /**
     * 修改编码规则
     */
    @PreAuthorize("@ss.hasPermi('system:coderule:edit')")
    @Log(title = "编码规则", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody SysCodeRule rule)
    {
        if (!codeRuleService.checkRuleCodeUnique(rule))
        {
            return error("修改规则'" + rule.getRuleCode() + "'失败，规则标识已存在");
        }
        return toAjax(codeRuleService.updateCodeRule(rule));
    }

    /**
     * 删除编码规则
     */
    @PreAuthorize("@ss.hasPermi('system:coderule:remove')")
    @Log(title = "编码规则", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(codeRuleService.deleteCodeRuleByIds(ids));
    }
}
