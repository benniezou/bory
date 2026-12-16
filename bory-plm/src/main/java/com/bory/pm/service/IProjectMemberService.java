package com.bory.pm.service;

import com.bory.pm.domain.ProjectMember;
import com.bory.pm.domain.dto.MemberSaveDTO;
import java.util.List;

/**
 * 项目成员服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IProjectMemberService
{
    ProjectMember getMemberById(Long id);

    /** 项目成员清单，memberStatus 为空则不过滤 */
    List<ProjectMember> listProjectMembers(Long projectId, String memberStatus);

    /** 添加成员：角色校验字典 erp_pm_project_member_role，项目内 ACTIVE 成员最多一名主成员 */
    Long addMember(MemberSaveDTO dto);

    /** 修改角色/职责/主要成员标记 */
    boolean updateMember(MemberSaveDTO dto);

    /** 成员退出：member_status=LEFT，leave_date=当天 */
    boolean leaveMember(Long id);
}
