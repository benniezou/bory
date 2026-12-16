package com.bory.mes.production.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.mes.production.domain.ProdTeam;
import com.bory.mes.production.domain.ProdTeamMember;

/**
 * 班组主档与成员历史 Service 接口（Q090 / BORY-12-0169）
 * <p>
 * 班组主档 CRUD（编码 PROD_TEAM 发号、启用/停用守卫）之外维护成员履历：
 * 入组按 prod_employee 落姓名/工种快照，离组只写 leave_time 不删行，历史可追溯。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public interface IProdTeamService
{
    /** 状态：启用 */
    String STATUS_ENABLED = "ENABLED";

    /** 状态：停用 */
    String STATUS_DISABLED = "DISABLED";

    /**
     * 班组分页查询（编码/名称模糊，车间/工作中心/状态精确）
     */
    IPage<ProdTeam> selectTeamPage(Page<ProdTeam> page, ProdTeam query);

    /**
     * 按ID查询班组详情（回填车间/工作中心名称与在组人数）
     */
    ProdTeam selectTeamById(Long id);

    /**
     * 新建班组：编码由统一编码中心 PROD_TEAM 发号，状态缺省 ENABLED；
     * 车间/工作中心填了必须存在且启用，负责人按 sys_user 落姓名快照
     *
     * @return 发号后的班组（含编码与主键）
     */
    ProdTeam createTeam(ProdTeam team, String operator);

    /**
     * 修改班组主档（编码不可改；状态 ENABLED/DISABLED 在此维护）
     */
    void updateTeam(ProdTeam team, String operator);

    /**
     * 批量逻辑删除班组；有在组成员即拒绝（可先离组或改为停用）
     *
     * @return 删除行数
     */
    int deleteTeamByIds(Long[] ids);

    /**
     * 班组成员履历列表（activeOnly = 仅当前在组）
     */
    List<ProdTeamMember> selectMembers(Long teamId, boolean activeOnly);

    /**
     * 成员入组：班组启用、人员档案存在且启用、同人同组不可重复在组；
     * 姓名/工种按档案落快照，join_time 缺省取当前时间
     */
    ProdTeamMember addMember(ProdTeamMember member, String operator);

    /**
     * 成员离组：给在组记录写 leave_time（幂等拒绝重复离组），历史行保留
     */
    void leaveMember(Long memberId, String operator);
}
