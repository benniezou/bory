package com.bory.sop.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.SecurityUtils;
import com.bory.sop.domain.SopReviewPolicy;
import com.bory.sop.domain.SopReviewPolicyStage;
import com.bory.sop.service.ISopReviewPolicyService;

/**
 * 审核策略配置（§5）：DEFAULT 兜底由种子预置且保留编码不可新建；变更只影响后续提交
 * （在审轮次消费冻结快照）。§10 未单列权限串，归口 sop:standard 系列（自裁决策，报告注明）。
 */
@RestController
@RequestMapping("/sop/policy")
public class SopPolicyController extends BaseController
{
    private final ISopReviewPolicyService policyService;

    public SopPolicyController(ISopReviewPolicyService policyService)
    {
        this.policyService = policyService;
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize)
    {
        IPage<SopReviewPolicy> page = policyService.page(pageNum, pageSize);
        TableDataInfo table = new TableDataInfo(page.getRecords(), page.getTotal());
        table.setCode(200);
        table.setMsg("查询成功");
        return table;
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:query') or @ss.hasPermi('sop:standard:edit') or @ss.hasPermi('sop:standard:submit')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id)
    {
        List<SopReviewPolicyStage> stages = policyService.listStages(id);
        return AjaxResult.success(stages);
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:edit')")
    @Log(title = "SOP审核策略", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody PolicyForm form)
    {
        return AjaxResult.success(policyService.save(form.getPolicy(), form.getStages(), SecurityUtils.getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:edit')")
    @Log(title = "SOP审核策略", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody PolicyForm form)
    {
        policyService.update(form.getPolicy(), form.getStages(), SecurityUtils.getUserId());
        return AjaxResult.success();
    }

    /** 策略 + 阶段复合表单。 */
    public static class PolicyForm
    {
        private SopReviewPolicy policy;

        private List<SopReviewPolicyStage> stages;

        public SopReviewPolicy getPolicy()
        {
            return policy;
        }

        public void setPolicy(SopReviewPolicy policy)
        {
            this.policy = policy;
        }

        public List<SopReviewPolicyStage> getStages()
        {
            return stages;
        }

        public void setStages(List<SopReviewPolicyStage> stages)
        {
            this.stages = stages;
        }
    }
}
