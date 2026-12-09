package com.bory.pm.service;

import com.bory.pm.domain.PmProjectMember;
import com.bory.pm.domain.dto.PmMemberSaveDTO;
import java.util.List;

/**
 * 项目成员服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmProjectMemberService
{
    PmProjectMember getMemberById(Long id);

    /** 项目成员清单，memberStatus 为空则不过滤 */
    List<PmProjectMember> listProjectMembers(Long projectId, String memberStatus);

    /** 添加成员：角色校验字典 erp_pm_project_member_role，项目内 ACTIVE 成员最多一名主成员 */
    Long addMember(PmMemberSaveDTO dto);

    /** 修改角色/职责/主要成员标记 */
    boolean updateMember(PmMemberSaveDTO dto);

    /** 成员退出：member_status=LEFT，leave_date=当天 */
    boolean leaveMember(Long id);
}
