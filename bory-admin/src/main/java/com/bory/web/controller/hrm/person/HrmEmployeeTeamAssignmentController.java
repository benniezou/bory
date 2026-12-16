package com.bory.web.controller.hrm.person;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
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
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.hrm.person.domain.HrEmployeeTeamAssignment;
import com.bory.hrm.person.dto.HrmTeamAssignmentDtos;
import com.bory.hrm.person.service.ITeamAssignmentService;

/**
 * 班组派工Controller（spec §4.2，标准五动作）。
 * <p>
 * production_team_id 仅逻辑引用生产模块班组主数据（不建 FK、不依赖 bory-mes）；
 * 写操作操作人取登录态 getUserId()（Ruling L/U）。
 * 权限粒度：hrm:employee-team-assignment:list|query|add|edit|remove。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Validated
@RestController
@RequestMapping("/hrm/employee-team-assignment")
public class HrmEmployeeTeamAssignmentController extends BaseController
{
    @Autowired
    private ITeamAssignmentService teamAssignmentService;

    @PreAuthorize("@ss.hasPermi('hrm:employee-team-assignment:list')")
    @GetMapping("/list")
    public TableDataInfo list(HrEmployeeTeamAssignment query)
    {
        return getDataTable(teamAssignmentService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-team-assignment:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(teamAssignmentService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-team-assignment:add')")
    @Log(title = "班组派工", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody HrmTeamAssignmentDtos.TeamAssignmentSaveDTO dto)
    {
        return success(teamAssignmentService.create(dto, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-team-assignment:edit')")
    @Log(title = "班组派工", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody HrmTeamAssignmentDtos.TeamAssignmentUpdateDTO dto)
    {
        return success(teamAssignmentService.update(dto, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-team-assignment:remove')")
    @Log(title = "班组派工", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        teamAssignmentService.remove(id, getUserId());
        return success();
    }
}
