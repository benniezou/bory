package com.bory.web.controller.hrm.person;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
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
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.hrm.person.domain.HrEmployeeChange;
import com.bory.hrm.person.dto.HrmPersonDtos;
import com.bory.hrm.person.service.IChangeService;

/**
 * 人事异动Controller（spec §4.2，审批/执行双轨）。
 * <p>
 * 标准动作 list/query/add + 专用动作 approve（PUT /approve/{id}，条件迁移 DRAFT/PENDING →
 * APPROVED）与 execute（PUT /execute/{id}，消费 after_snapshot 落库并回写 execute_status）。
 * 公司归属由服务端上下文决定；写操作操作人取登录态 getUserId()（Ruling L/X）。
 * 权限粒度：hrm:employee-change:list|query|add|approve|execute。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Validated
@RestController
@RequestMapping("/hrm/employee-change")
public class HrmEmployeeChangeController extends BaseController
{
    @Autowired
    private IChangeService changeService;

    @PreAuthorize("@ss.hasPermi('hrm:employee-change:list')")
    @GetMapping("/list")
    public TableDataInfo list(HrEmployeeChange query)
    {
        return getDataTable(changeService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-change:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(changeService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-change:add')")
    @Log(title = "人事异动", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody HrmPersonDtos.ChangeSaveDTO dto)
    {
        return success(changeService.create(dto, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-change:approve')")
    @Log(title = "人事异动审批", businessType = BusinessType.UPDATE)
    @PutMapping("/approve/{id}")
    public AjaxResult approve(@PathVariable Long id)
    {
        changeService.approve(id, getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-change:execute')")
    @Log(title = "人事异动执行", businessType = BusinessType.UPDATE)
    @PutMapping("/execute/{id}")
    public AjaxResult execute(@PathVariable Long id)
    {
        changeService.execute(id, getUserId());
        return success();
    }
}
