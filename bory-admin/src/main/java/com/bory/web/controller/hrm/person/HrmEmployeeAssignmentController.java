package com.bory.web.controller.hrm.person;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.hrm.person.domain.HrEmployeeAssignment;
import com.bory.hrm.person.service.IAssignmentService;

/**
 * 组织任职Controller（spec §4.2）。
 * <p>
 * 只读查询面：list（可按 employeeId/orgId/assignmentType/assignmentStatus 过滤）+ query。
 * 任职写入口径由人事异动单（HrmEmployeeChangeController）审批执行落库，本控制器不直开写接口；
 * 公司归属由服务端上下文决定。
 * 权限粒度：hrm:employee-assignment:list|query。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Validated
@RestController
@RequestMapping("/hrm/employee-assignment")
public class HrmEmployeeAssignmentController extends BaseController
{
    @Autowired
    private IAssignmentService assignmentService;

    @PreAuthorize("@ss.hasPermi('hrm:employee-assignment:list')")
    @GetMapping("/list")
    public TableDataInfo list(HrEmployeeAssignment query)
    {
        return getDataTable(assignmentService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-assignment:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(assignmentService.getInfo(id));
    }
}
