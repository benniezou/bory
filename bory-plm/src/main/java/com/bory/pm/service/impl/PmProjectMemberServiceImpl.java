package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.constant.UserConstants;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProjectMember;
import com.bory.pm.domain.dto.PmMemberSaveDTO;
import com.bory.pm.mapper.PmProjectMemberMapper;
import com.bory.pm.service.IPmProjectMemberService;
import com.bory.pm.service.IPmProjectService;
import com.bory.system.service.ISysDictTypeService;
import com.bory.system.service.ISysUserService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * 项目成员服务实现
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class PmProjectMemberServiceImpl implements IPmProjectMemberService
{
    /** 字典：项目成员角色 */
    private static final String DICT_MEMBER_ROLE = "erp_pm_project_member_role";

    /** 已退出成员状态（字典 erp_pm_project_member_status 种子值 LEFT） */
    private static final String MEMBER_LEFT = "LEFT";

    private final PmProjectMemberMapper memberMapper;
    private final IPmProjectService projectService;
    private final ISysDictTypeService dictTypeService;
    private final ISysUserService userService;

    public PmProjectMemberServiceImpl(PmProjectMemberMapper memberMapper,
                                      IPmProjectService projectService,
                                      ISysDictTypeService dictTypeService,
                                      ISysUserService userService)
    {
        this.memberMapper = memberMapper;
        this.projectService = projectService;
        this.dictTypeService = dictTypeService;
        this.userService = userService;
    }

    @Override
    public PmProjectMember getMemberById(Long id)
    {
        return requireMember(id);
    }

    @Override
    public List<PmProjectMember> listProjectMembers(Long projectId, String memberStatus)
    {
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<PmProjectMember> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectMember::getProjectId, projectId)
                .eq(StringUtils.hasText(memberStatus), PmProjectMember::getMemberStatus, memberStatus)
                .orderByDesc(PmProjectMember::getIsPrimary)
                .orderByAsc(PmProjectMember::getJoinDate)
                .orderByAsc(PmProjectMember::getGmtCreate);
        return memberMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addMember(PmMemberSaveDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        if (dto.getUserId() == null)
        {
            throw new ServiceException("成员用户ID不能为空");
        }
        projectService.requireProjectAdminAccess(dto.getProjectId());
        String roleCode = StringUtils.hasText(dto.getRoleCode())
                ? requireDictValue(DICT_MEMBER_ROLE, dto.getRoleCode(), "项目角色")
                : defaultDictValue(DICT_MEMBER_ROLE, "项目角色");
        SysUser user = userService.selectUserById(dto.getUserId());
        if (user == null || "2".equals(user.getIsDeleted()))
        {
            throw new ServiceException("成员用户不存在");
        }
        if (!UserConstants.NORMAL.equals(user.getStatus()))
        {
            throw new ServiceException("成员用户已停用，不能加入项目");
        }
        Integer isPrimary = Integer.valueOf(1).equals(dto.getIsPrimary()) ? 1 : 0;
        LocalDate joinDate = dto.getJoinDate() == null ? LocalDate.now() : dto.getJoinDate();

        PmProjectMember existing = findMember(dto.getProjectId(), dto.getUserId(), roleCode, null);
        if (existing != null && !MEMBER_LEFT.equals(existing.getMemberStatus()))
        {
            throw new ServiceException("该成员在本项目已存在相同角色：" + roleCode);
        }
        if (existing != null)
        {
            // 退出后重新加入：复用原行，避免唯一键冲突
            existing.setMemberStatus(PmConstants.MEMBER_ACTIVE);
            existing.setJoinDate(joinDate);
            existing.setLeaveDate(null);
            existing.setIsPrimary(isPrimary);
            existing.setResponsibility(dto.getResponsibility());
            existing.setMemberDeptId(user.getDeptId());
            if (dto.getRemark() != null)
            {
                existing.setRemark(dto.getRemark());
            }
            int rows = memberMapper.updateById(existing);
            OptimisticLockUtils.checkUpdated(rows, "项目成员");
            if (isPrimary == 1)
            {
                clearOtherPrimary(dto.getProjectId(), existing.getId());
            }
            return existing.getId();
        }

        PmProjectMember member = new PmProjectMember();
        member.setProjectId(dto.getProjectId());
        member.setUserId(dto.getUserId());
        member.setMemberDeptId(user.getDeptId());
        member.setRoleCode(roleCode);
        member.setResponsibility(dto.getResponsibility());
        member.setIsPrimary(isPrimary);
        member.setJoinDate(joinDate);
        member.setMemberStatus(PmConstants.MEMBER_ACTIVE);
        member.setRemark(dto.getRemark());
        try
        {
            memberMapper.insert(member);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该成员在本项目已存在相同角色：" + roleCode);
        }
        if (isPrimary == 1)
        {
            clearOtherPrimary(dto.getProjectId(), member.getId());
        }
        return member.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateMember(PmMemberSaveDTO dto)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("成员ID不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "项目成员");
        PmProjectMember member = requireMember(dto.getId());
        projectService.requireProjectAdminAccess(member.getProjectId());
        if (!PmConstants.MEMBER_ACTIVE.equals(member.getMemberStatus()))
        {
            throw new ServiceException("仅 ACTIVE 状态的成员可以修改");
        }
        if (dto.getProjectId() != null && !Objects.equals(dto.getProjectId(), member.getProjectId()))
        {
            throw new ServiceException("成员不允许跨项目移动");
        }
        if (dto.getUserId() != null && !Objects.equals(dto.getUserId(), member.getUserId()))
        {
            throw new ServiceException("成员用户不允许变更，请先退出后重新添加");
        }
        if (StringUtils.hasText(dto.getRoleCode())
                && !Objects.equals(dto.getRoleCode(), member.getRoleCode()))
        {
            String roleCode = requireDictValue(DICT_MEMBER_ROLE, dto.getRoleCode(), "项目角色");
            PmProjectMember duplicated = findMember(member.getProjectId(), member.getUserId(), roleCode, member.getId());
            if (duplicated != null && !MEMBER_LEFT.equals(duplicated.getMemberStatus()))
            {
                throw new ServiceException("该成员在本项目已存在相同角色：" + roleCode);
            }
            if (duplicated != null)
            {
                throw new ServiceException("该成员在本项目存在同角色的退出记录，请直接重新添加");
            }
            member.setRoleCode(roleCode);
        }
        if (dto.getResponsibility() != null)
        {
            member.setResponsibility(dto.getResponsibility());
        }
        if (dto.getJoinDate() != null)
        {
            member.setJoinDate(dto.getJoinDate());
        }
        if (dto.getRemark() != null)
        {
            member.setRemark(dto.getRemark());
        }
        if (dto.getIsPrimary() != null)
        {
            int isPrimary = Integer.valueOf(1).equals(dto.getIsPrimary()) ? 1 : 0;
            member.setIsPrimary(isPrimary);
            if (isPrimary == 1)
            {
                clearOtherPrimary(member.getProjectId(), member.getId());
            }
        }
        member.setVersion(dto.getVersion());
        int rows;
        try
        {
            rows = memberMapper.updateById(member);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该成员在本项目已存在相同角色：" + member.getRoleCode());
        }
        OptimisticLockUtils.checkUpdated(rows, "项目成员");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean leaveMember(Long id)
    {
        PmProjectMember member = requireMember(id);
        projectService.requireProjectAdminAccess(member.getProjectId());
        if (MEMBER_LEFT.equals(member.getMemberStatus()))
        {
            throw new ServiceException("成员已退出，请勿重复操作");
        }
        member.setMemberStatus(MEMBER_LEFT);
        member.setLeaveDate(LocalDate.now());
        member.setIsPrimary(0);
        int rows = memberMapper.updateById(member);
        OptimisticLockUtils.checkUpdated(rows, "项目成员");
        return true;
    }

    /* ================= 内部方法 ================= */

    private PmProjectMember requireMember(Long id)
    {
        PmProjectMember member = memberMapper.selectById(id);
        if (member == null)
        {
            throw new ServiceException("项目成员不存在或已删除");
        }
        return member;
    }

    /**
     * 按唯一键 (project_id, user_id, role_code) 查成员，excludeId 用于编辑时排除自身。
     */
    private PmProjectMember findMember(Long projectId, Long userId, String roleCode, Long excludeId)
    {
        LambdaQueryWrapper<PmProjectMember> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectMember::getProjectId, projectId)
                .eq(PmProjectMember::getUserId, userId)
                .eq(PmProjectMember::getRoleCode, roleCode)
                .ne(excludeId != null, PmProjectMember::getId, excludeId)
                .last("LIMIT 1");
        List<PmProjectMember> rows = memberMapper.selectList(wrapper);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /**
     * ACTIVE 成员中最多一名主成员：设置主成员时清掉其他人的 is_primary。
     */
    private void clearOtherPrimary(Long projectId, Long keepMemberId)
    {
        LambdaUpdateWrapper<PmProjectMember> update = Wrappers.lambdaUpdate();
        update.set(PmProjectMember::getIsPrimary, 0)
                .eq(PmProjectMember::getProjectId, projectId)
                .eq(PmProjectMember::getMemberStatus, PmConstants.MEMBER_ACTIVE)
                .eq(PmProjectMember::getIsPrimary, 1)
                .ne(keepMemberId != null, PmProjectMember::getId, keepMemberId);
        memberMapper.update(null, update);
    }

    private String requireDictValue(String dictType, String value, String label)
    {
        if (!StringUtils.hasText(value))
        {
            throw new ServiceException(label + "不能为空");
        }
        List<SysDictData> dictData = requireDictData(dictType, label);
        boolean matched = dictData.stream()
                .anyMatch(item -> value.equals(item.getDictValue()));
        if (!matched)
        {
            throw new ServiceException(label + "不在字典 " + dictType + " 的取值范围内：" + value);
        }
        return value;
    }

    /**
     * 字典默认值：优先 is_default=Y，其次取第一条（种子值 PM）。
     */
    private String defaultDictValue(String dictType, String label)
    {
        List<SysDictData> dictData = requireDictData(dictType, label);
        return dictData.stream()
                .filter(item -> "Y".equals(item.getIsDefault()))
                .map(SysDictData::getDictValue)
                .findFirst()
                .orElse(dictData.get(0).getDictValue());
    }

    private List<SysDictData> requireDictData(String dictType, String label)
    {
        List<SysDictData> dictData = dictTypeService.selectDictDataByType(dictType);
        if (dictData == null || dictData.isEmpty())
        {
            throw new ServiceException("字典 " + dictType + " 未配置，" + label + "无法校验");
        }
        return dictData;
    }
}
