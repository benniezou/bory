package com.bory.web.controller.production.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.mes.production.domain.ProdTeam;
import com.bory.mes.production.domain.ProdTeamMember;
import com.bory.mes.production.service.IProdTeamService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 班组主档与成员历史 Controller（Q090 / BORY-12-0169）
 * <p>
 * 班组编码由统一编码中心 PROD_TEAM 发号；车间/工作中心为可选引用（填了必须启用）。
 * 成员履历一行一段（入组/离组时间区间），离组不删行，有在组成员的班组拒删。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@RestController
@RequestMapping("/production/team")
public class ProdTeamController extends BaseController
{
    @Autowired
    private IProdTeamService teamService;

    /**
     * 班组分页列表（编码/名称模糊，车间/工作中心/状态精确）
     */
    @PreAuthorize("@ss.hasPermi('production:team:list')")
    @GetMapping("/list")
    public TableDataInfo list(ProdTeam query)
    {
        return getDataTable(teamService.selectTeamPage(startPage(), query));
    }

    /**
     * 班组详情
     */
    @PreAuthorize("@ss.hasPermi('production:team:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(teamService.selectTeamById(id));
    }

    /**
     * 新建班组：编码由统一编码中心 PROD_TEAM 发号
     */
    @PreAuthorize("@ss.hasPermi('production:team:add')")
    @Log(title = "班组", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "班组正在创建，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ProdTeam team)
    {
        return success(teamService.createTeam(team, getUsername()));
    }

    /**
     * 修改班组主档（编码不可改，启停状态在此维护）
     */
    @PreAuthorize("@ss.hasPermi('production:team:edit')")
    @Log(title = "班组", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody ProdTeam team)
    {
        teamService.updateTeam(team, getUsername());
        return success();
    }

    /**
     * 批量删除班组（有在组成员即拒绝）
     */
    @PreAuthorize("@ss.hasPermi('production:team:remove')")
    @Log(title = "班组", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(teamService.deleteTeamByIds(ids));
    }

    /**
     * 成员履历列表（activeOnly=true 仅当前在组）
     */
    @PreAuthorize("@ss.hasPermi('production:team:query')")
    @GetMapping("/{id}/members")
    public AjaxResult members(@PathVariable Long id,
                              @RequestParam(defaultValue = "false") boolean activeOnly)
    {
        return success(teamService.selectMembers(id, activeOnly));
    }

    /**
     * 成员入组（姓名/工种按人员档案落快照）
     */
    @PreAuthorize("@ss.hasPermi('production:team:edit')")
    @Log(title = "班组成员", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "成员入组正在处理，请勿重复提交")
    @PostMapping("/member")
    public AjaxResult addMember(@Valid @RequestBody ProdTeamMember member)
    {
        return success(teamService.addMember(member, getUsername()));
    }

    /**
     * 成员离组（写 leave_time，历史行保留）
     */
    @PreAuthorize("@ss.hasPermi('production:team:edit')")
    @Log(title = "班组成员", businessType = BusinessType.UPDATE)
    @PutMapping("/member/{memberId}/leave")
    public AjaxResult leaveMember(@PathVariable Long memberId)
    {
        teamService.leaveMember(memberId, getUsername());
        return success();
    }
}
