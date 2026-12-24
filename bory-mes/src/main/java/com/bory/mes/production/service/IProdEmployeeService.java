package com.bory.mes.production.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.mes.production.domain.ProdEmployee;
import com.bory.mes.production.domain.ProdEmployeeSkill;

/**
 * 生产人员扩展主档 Service 接口（Q090 / BORY-12-0169）
 * <p>
 * 复用 sys_user：建档即绑定用户（一人一档），工种/技能/资质/有效期/状态在本域维护；
 * 技能与资质明细随主档子表 prod_employee_skill 维护。报工接线只暴露
 * {@link #selectActiveByUserId}（存在性 + 停用守卫 + 姓名快照来源）。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public interface IProdEmployeeService
{
    /** 状态：启用 */
    String STATUS_ENABLED = "ENABLED";

    /** 状态：停用 */
    String STATUS_DISABLED = "DISABLED";

    /**
     * 人员档案分页查询（编码/姓名/工种模糊，用户/状态精确）
     */
    IPage<ProdEmployee> selectEmployeePage(Page<ProdEmployee> page, ProdEmployee query);

    /**
     * 按ID查询人员档案详情（含技能/资质条数与登录账号回填）
     */
    ProdEmployee selectEmployeeById(Long id);

    /**
     * 按 sys_user.user_id 查询有效人员档案（可空 = 未建档）
     */
    ProdEmployee selectActiveByUserId(Long userId);

    /**
     * 新建人员档案：编码由统一编码中心 PROD_EMPLOYEE 发号，状态缺省 ENABLED；
     * 用户必须存在于 sys_user 且未建档，姓名按 sys_user 快照
     *
     * @return 发号后的档案（含编码与主键）
     */
    ProdEmployee createEmployee(ProdEmployee employee, String operator);

    /**
     * 修改人员档案（编码/user_id 不可改；状态 ENABLED/DISABLED 在此维护）
     */
    void updateEmployee(ProdEmployee employee, String operator);

    /**
     * 批量逻辑删除人员档案（连带逻辑删除其技能/资质明细）；
     * 被有效报工单引用（operator_id）或在班组在组即拒绝
     *
     * @return 删除行数
     */
    int deleteEmployeeByIds(Long[] ids);

    /**
     * 档案下技能/资质明细列表（activeOnly = 仅启用行）
     */
    List<ProdEmployeeSkill> selectSkills(Long employeeId, boolean activeOnly);

    /**
     * 新增技能/资质明细（有效期区间校验：valid_until 不早于 valid_from）
     */
    ProdEmployeeSkill createSkill(ProdEmployeeSkill skill, String operator);

    /**
     * 修改技能/资质明细（employee_id 不可改）
     */
    void updateSkill(ProdEmployeeSkill skill, String operator);

    /**
     * 批量逻辑删除技能/资质明细
     *
     * @return 删除行数
     */
    int deleteSkillByIds(Long[] ids);
}
