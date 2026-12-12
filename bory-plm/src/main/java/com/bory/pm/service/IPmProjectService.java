package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.PmProject;
import com.bory.pm.domain.PmProjectStatusLog;
import com.bory.pm.domain.dto.PmProjectStatusDTO;
import com.bory.pm.domain.vo.PmProjectOverviewVO;
import java.util.List;

/**
 * 项目主档服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmProjectService
{
    /** 分页查询项目 */
    IPage<PmProject> pageProjects(Page<PmProject> page, PmProject query);

    /** 我的项目（负责人或进行中的项目成员） */
    IPage<PmProject> pageMyProjects(Page<PmProject> page, PmProject query, Long userId);

    PmProject getProjectById(Long id);

    /** 新增项目：客户/产品快照、PROJECT 取号、初始状态 DRAFT */
    Long createProject(PmProject project);

    /** 编辑项目：状态与编号不可经此修改 */
    boolean updateProject(PmProject project);

    /** 删除项目：仅 DRAFT 允许 */
    boolean deleteProjects(Long[] ids);

    /** 状态流转 SUBMIT/PAUSE/RESUME/CANCEL，并写状态履历 */
    boolean changeStatus(Long id, PmProjectStatusDTO dto);

    List<PmProjectStatusLog> listStatusLog(Long projectId);

    PmProjectOverviewVO getOverview(Long projectId);

    /** 断言项目存在且可编辑（未结项、未取消），返回项目 */
    PmProject requireEditableProject(Long projectId);

    /** 按顶层任务权重重算项目进度 */
    void recalcProjectProgress(Long projectId);

    /** 当前用户是否可读取项目：管理员/全量数据权限、负责人、在项成员 */
    boolean canReadProject(Long projectId);

    /** 断言当前用户可读取项目，否则抛 403 */
    void requireProjectReadAccess(Long projectId);

    /** 当前用户是否可写入项目数据：管理员/全量数据权限、负责人、在项成员 */
    boolean canWriteProject(Long projectId);

    /** 断言当前用户可写入项目数据，否则抛 403 */
    void requireProjectWriteAccess(Long projectId);

    /** 当前用户是否可管理项目本体：管理员/全量数据权限、负责人 */
    boolean canAdminProject(Long projectId);

    /** 断言当前用户可管理项目本体（改/删/状态/成员），否则抛 403 */
    void requireProjectAdminAccess(Long projectId);

    /** 当前用户可读取的项目ID；管理员/全量数据权限返回 null，表示不受限 */
    List<Long> listReadableProjectIds();
}
