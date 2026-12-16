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
import com.bory.hrm.person.domain.HrEmployeeSkill;
import com.bory.hrm.person.dto.HrmSkillDtos;
import com.bory.hrm.person.service.ISkillService;

/**
 * 员工技能Controller（spec §4.2，标准五动作 + verify 核验动作）。
 * <p>
 * 核验结果不可手改：verificationStatus/verifiedBy/verifiedTime 只经
 * POST /{id}/verify 由服务端盖章（Ruling AD），edit 不含核验列。
 * 写操作操作人取登录态 getUserId()（Ruling L/U）。
 * 权限粒度：hrm:employee-skill:list|query|add|edit|remove|verify。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Validated
@RestController
@RequestMapping("/hrm/employee-skill")
public class HrmEmployeeSkillController extends BaseController
{
    @Autowired
    private ISkillService skillService;

    @PreAuthorize("@ss.hasPermi('hrm:employee-skill:list')")
    @GetMapping("/list")
    public TableDataInfo list(HrEmployeeSkill query)
    {
        return getDataTable(skillService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-skill:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(skillService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-skill:add')")
    @Log(title = "员工技能", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody HrmSkillDtos.SkillSaveDTO dto)
    {
        return success(skillService.create(dto, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-skill:edit')")
    @Log(title = "员工技能", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody HrmSkillDtos.SkillUpdateDTO dto)
    {
        return success(skillService.update(dto, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-skill:remove')")
    @Log(title = "员工技能", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        skillService.remove(id, getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-skill:verify')")
    @Log(title = "员工技能核验", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/verify")
    public AjaxResult verify(@PathVariable Long id)
    {
        skillService.verify(id, getUserId());
        return success();
    }
}
