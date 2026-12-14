package com.bory.hrm.organization.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.organization.domain.HrOrg;

/**
 * 组织域服务（spec §5.1）。
 * <p>
 * 公司归属统一来自 HrmCompanyContext；所有结构变更（建根/建/移/启停/删）在同一事务内
 * 先锁 hr_org_structure_lock 行、校验 structureVersion、成功后 version+1 并写 hr_org_change_log。
 * operatorId 由 Controller 从登录态取（Ruling G：审计留痕必须有操作人）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public interface IOrganizationService
{
    /** 组织分页：本公司 + 可选 orgName（模糊）/orgType/status 过滤。 */
    Page<HrOrg> selectPage(Page<HrOrg> page, HrOrg query);

    /** 组织树：本公司全部未删组织按 sortOrder 组装（根 parentId = null）。 */
    List<HrOrg> listTree();

    /** 组织详情（校验公司归属）。 */
    HrOrg getInfo(Long id);

    /** 建根组织（单根约束：root_org_id 为空才允许）。 */
    HrOrg createRoot(Long operatorId);

    /** 新建组织（父须存在且 ACTIVE，编码服务端生成）。 */
    HrOrg create(HrOrg org, Long expectedVersion, Long operatorId);

    /** 修改组织属性（orgCode/orgType 不可改，沿用库中值；成功后结构版本 +1，spec §5.1）。 */
    HrOrg update(HrOrg org, Long expectedVersion, Long operatorId);

    /** 移动组织（自身/根/自身子树内不可移动），闭包行整体重建。 */
    void move(Long orgId, Long newParentId, Long expectedVersion, Long operatorId);

    /** 启停（根不可停用），结构版本 +1。 */
    void changeStatus(Long orgId, String status, Long expectedVersion, Long operatorId);

    /** 逻辑删除（根不可删、有子组织不可删）。 */
    void delete(Long orgId, Long operatorId);

    /** 当前组织结构版本（前端乐观锁基线；不存在则惰性建行后返回）。 */
    Long currentVersion();
}
