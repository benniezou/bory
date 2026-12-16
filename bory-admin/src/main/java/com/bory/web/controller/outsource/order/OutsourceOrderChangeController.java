package com.bory.web.controller.outsource.order;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.outsource.domain.OsOrderChange;
import com.bory.outsource.domain.dto.OsOrderChangeSaveDTO;
import com.bory.outsource.service.IOutsourceOrderChangeService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 委外订单变更 Controller：本层只做权限、分页与操作人透传。
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/outsource/order-changes")
public class OutsourceOrderChangeController extends BaseController
{
    @Autowired
    private IOutsourceOrderChangeService changeService;

    /**
     * 变更单分页列表
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:query')")
    @GetMapping("/list")
    public TableDataInfo list(OsOrderChange query)
    {
        return getDataTable(changeService.selectChangePage(startPage(), query));
    }

    /**
     * 发起变更（保存快照）
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:change')")
    @Log(title = "委外订单变更", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody OsOrderChangeSaveDTO dto)
    {
        return success(changeService.createChange(dto, getUsername()));
    }

    /**
     * 审批通过并回写
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:change')")
    @Log(title = "委外订单变更", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable Long id)
    {
        changeService.approveChange(id, getUsername());
        return success();
    }

    /**
     * 驳回
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:change')")
    @Log(title = "委外订单变更", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable Long id)
    {
        changeService.rejectChange(id, getUsername());
        return success();
    }
}
