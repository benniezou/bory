package com.bory.web.controller.pmc.plan;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pmc.domain.PmcChangeOrder;
import com.bory.pmc.domain.dto.PmcChangeSaveRequest;
import com.bory.pmc.service.IPmcChangeService;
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

/**
 * PMC 计划变更 Controller（/pmc/change）
 * <p>
 * 已审核 MPS 行 / 已排程任务的字段级修改闭环：申请（DRAFT 建单/改单）→ 提交（PENDING）→
 * 审核（APPROVED/REJECTED）→ 生效（逐行写回目标对象并留痕）。
 * 为什么必须审核后再生效：这些行是下游排程/承诺/监控的输入，直改会绕过产能占用与
 * pegging 一致性，且无第二人复核痕迹；可变更字段以服务端白名单为准（{@code /fields}），
 * 前端只渲染下拉与输入控件，不允许手写列名。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/pmc/change")
public class PmcChangeController extends BaseController
{
    @Autowired
    private IPmcChangeService changeService;

    /**
     * 可变更字段白名单（两种 biz_type 各一组：字段名/中文名/类型/必填/取值范围 + 显式排除项）
     */
    @PreAuthorize("@ss.hasPermi('pmc:change:list')")
    @GetMapping("/fields")
    public AjaxResult fields()
    {
        return success(changeService.selectChangeableFields());
    }

    /**
     * 变更单分页列表（单号/来源单号模糊，变更类型/来源类型/审核状态/生效状态精确），批量回填行数
     */
    @PreAuthorize("@ss.hasPermi('pmc:change:list')")
    @GetMapping("/list")
    public TableDataInfo list(PmcChangeOrder query)
    {
        return getDataTable(changeService.selectOrderPage(startPage(), query));
    }

    /**
     * 变更单详情（头 + 行，行含 old/new 值与逐行生效结果）
     */
    @PreAuthorize("@ss.hasPermi('pmc:change:query')")
    @GetMapping("/{id}")
    public AjaxResult getChange(@PathVariable Long id)
    {
        return success(changeService.selectOrderById(id));
    }

    /**
     * 新建变更单：PMC_CHANGE 发号；来源快照与行 old 值由服务端查库回填，DRAFT 起单
     */
    @PreAuthorize("@ss.hasPermi('pmc:change:add')")
    @Log(title = "PMC计划变更单", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody PmcChangeSaveRequest request)
    {
        return success(changeService.createOrder(request, getUsername()));
    }

    /**
     * 修改变更单：仅 DRAFT；行整体替换重编行号，old 值重新快照
     */
    @PreAuthorize("@ss.hasPermi('pmc:change:edit')")
    @Log(title = "PMC计划变更单", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody PmcChangeSaveRequest request)
    {
        changeService.updateOrder(request, getUsername());
        return success();
    }

    /**
     * 删除变更单：仅 DRAFT，逻辑删
     */
    @PreAuthorize("@ss.hasPermi('pmc:change:remove')")
    @Log(title = "PMC计划变更单", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        changeService.deleteOrders(ids, getUsername());
        return success();
    }

    /**
     * 提交审核：DRAFT → PENDING，校验至少一行且目标对象当前状态允许变更
     */
    @PreAuthorize("@ss.hasPermi('pmc:change:edit')")
    @Log(title = "PMC计划变更单", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable Long id)
    {
        changeService.submit(id, getUsername());
        return success();
    }

    /**
     * 审核：仅 PENDING 可审；通过置 APPROVED 等待生效，驳回记录意见且永不再生效
     */
    @PreAuthorize("@ss.hasPermi('pmc:change:audit')")
    @Log(title = "PMC计划变更单", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/audit")
    public AjaxResult audit(@PathVariable Long id, @Valid @RequestBody PmcChangeSaveRequest.AuditRequest request)
    {
        changeService.audit(id, request, getUsername());
        return success();
    }

    /**
     * 生效：仅 APPROVED 可执行，逐行写回目标对象（已成功行不回滚），返回逐行结果与头汇总；
     * 取消类（CANCEL）在单事务里执行整体取消（关行/取消任务 + pegging 释放），失败整体不生效
     */
    @PreAuthorize("@ss.hasPermi('pmc:change:apply')")
    @Log(title = "PMC计划变更生效", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/apply")
    public AjaxResult apply(@PathVariable Long id)
    {
        return success(changeService.apply(id, getUsername()));
    }
}
