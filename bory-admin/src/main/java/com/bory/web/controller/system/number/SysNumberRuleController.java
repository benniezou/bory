package com.bory.web.controller.system.number;

import java.util.List;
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
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.system.number.domain.SysNumberRule;
import com.bory.system.number.domain.SysNumberRuleSegment;
import com.bory.system.number.dto.NumberPreviewRequest;
import com.bory.system.number.dto.NumberRuleDesign;
import com.bory.system.number.service.ISysNumberRuleService;

/**
 * 统一业务编码规则 管理接口（系统管理 → 编码规则管理）
 * <p>
 * 预览与正式取号分离：预览走独立只读通路，不消耗流水；正式取号只允许业务服务层调用
 * BusinessNumberService，不通过本控制器暴露给前端，避免重复点击刷号。
 *
 * @author bory
 */
@RestController
@RequestMapping("/system/number/rule")
public class SysNumberRuleController extends BaseController
{
    @Autowired
    private ISysNumberRuleService numberRuleService;

    /**
     * 规则分页列表
     */
    @PreAuthorize("@ss.hasPermi('system:number:list')")
    @GetMapping("/list")
    public TableDataInfo list(SysNumberRule rule)
    {
        Page<SysNumberRule> page = startPage();
        return getDataTable(numberRuleService.selectRulePage(page, rule));
    }

    /**
     * 规则详情（含片段组合）
     */
    @PreAuthorize("@ss.hasPermi('system:number:query')")
    @GetMapping(value = "/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        SysNumberRule rule = numberRuleService.selectRuleById(id);
        AjaxResult result = success(rule);
        if (rule != null)
        {
            result.put("segments", numberRuleService.selectSegmentsByRuleId(id));
        }
        return result;
    }

    /**
     * 某规则标识的版本列表
     */
    @PreAuthorize("@ss.hasPermi('system:number:query')")
    @GetMapping("/versions/{ruleCode}")
    public AjaxResult versions(@PathVariable String ruleCode)
    {
        return success(numberRuleService.selectVersionsByRuleCode(ruleCode));
    }

    /**
     * 规则版本的片段组合
     */
    @PreAuthorize("@ss.hasPermi('system:number:query')")
    @GetMapping("/segments/{ruleId}")
    public AjaxResult segments(@PathVariable Long ruleId)
    {
        List<SysNumberRuleSegment> segments = numberRuleService.selectSegmentsByRuleId(ruleId);
        return success(segments);
    }

    /**
     * 新增规则草稿
     */
    @PreAuthorize("@ss.hasPermi('system:number:add')")
    @Log(title = "编码规则", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody NumberRuleDesign design)
    {
        return toAjax(numberRuleService.saveDraft(design));
    }

    /**
     * 修改规则：草稿直接保存；已发布/停用版本仅管理员可直接修订（按原版本原地生效）
     */
    @PreAuthorize("@ss.hasPermi('system:number:edit')")
    @Log(title = "编码规则", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody NumberRuleDesign design)
    {
        return toAjax(numberRuleService.saveDraft(design));
    }

    /**
     * 删除草稿
     */
    @PreAuthorize("@ss.hasPermi('system:number:remove')")
    @Log(title = "编码规则", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        return toAjax(numberRuleService.deleteDraft(id));
    }

    /**
     * 复制为下一版本草稿
     */
    @PreAuthorize("@ss.hasPermi('system:number:add')")
    @Log(title = "编码规则", businessType = BusinessType.INSERT)
    @PostMapping("/copy/{id}")
    public AjaxResult copy(@PathVariable Long id)
    {
        return success(numberRuleService.copyRule(id));
    }

    /**
     * 规则校验（设计器保存前自检）
     */
    @PreAuthorize("@ss.hasPermi('system:number:query')")
    @PostMapping("/validate")
    public AjaxResult validate(@RequestBody NumberRuleDesign design)
    {
        numberRuleService.validateRule(design);
        return success("校验通过");
    }

    /**
     * 编码预览（不消耗流水；缺失字段显示 [field] 占位符）
     */
    @PreAuthorize("@ss.hasPermi('system:number:query')")
    @PostMapping("/preview")
    public AjaxResult preview(@RequestBody NumberPreviewRequest request)
    {
        return success(numberRuleService.preview(request));
    }

    /**
     * 发布草稿（启用并接管同族旧版本）
     */
    @PreAuthorize("@ss.hasPermi('system:number:publish')")
    @Log(title = "编码规则", businessType = BusinessType.UPDATE)
    @PostMapping("/publish/{id}")
    public AjaxResult publish(@PathVariable Long id)
    {
        return toAjax(numberRuleService.publish(id));
    }

    /**
     * 停用规则版本
     */
    @PreAuthorize("@ss.hasPermi('system:number:publish')")
    @Log(title = "编码规则", businessType = BusinessType.UPDATE)
    @PostMapping("/disable/{id}")
    public AjaxResult disable(@PathVariable Long id)
    {
        return toAjax(numberRuleService.disable(id));
    }
}
