package com.bory.web.controller.pm.project;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.dto.PmMemberSaveDTO;
import com.bory.pm.service.IPmProjectMemberService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 项目成员Controller
 * <p>
 * 库内没有 pm:member:* 权限种子，按裁定复用项目查询/编辑权限。
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/member")
public class PmProjectMemberController extends BaseController
{
    private final IPmProjectMemberService memberService;

    public PmProjectMemberController(IPmProjectMemberService memberService)
    {
        this.memberService = memberService;
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/project/{projectId}")
    public AjaxResult listByProject(@PathVariable Long projectId,
                                    @RequestParam(required = false) String memberStatus)
    {
        return success(memberService.listProjectMembers(projectId, memberStatus));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(memberService.getMemberById(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目成员", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody PmMemberSaveDTO dto)
    {
        Long id = memberService.addMember(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目成员", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody PmMemberSaveDTO dto)
    {
        return toAjax(memberService.updateMember(dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目成员退出", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/leave")
    public AjaxResult leave(@PathVariable Long id)
    {
        return toAjax(memberService.leaveMember(id));
    }
}
