package com.bory.hrm.position.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.position.domain.PositionRelation;

/**
 * 岗位上下级关系服务（标准分页 CRUD + 按岗位查询）。
 * <p>
 * 公司归属统一来自 CompanyContext；父子岗位须存在且属本公司；生效期间按
 * {@code [effectiveStartDate, effectiveEndDate)} 解释，ACTIVE 关系同父子同类型期间不允许重叠，
 * REPORT_TO 关系不允许成环；update 冻结 parentPositionId/childPositionId/relationType/effectiveStartDate，
 * 仅允许修改 effectiveEndDate/status/remark；create/update/remove 均以 Long operatorId 为末参（Ruling U）。
 * </p>
 *
 * @author bory
 * @date 2026-12-25
 */
public interface IPositionRelationService
{
    /** 岗位上下级关系分页（本公司 + 可选 parent/child/relationType/status 精确过滤，按生效开始日、ID 倒序）。 */
    Page<PositionRelation> selectPage(Page<PositionRelation> page, PositionRelation query);

    /** 按岗位查询上下级关系（该岗位作为上级或下级的全部记录；校验岗位存在且属本公司）。 */
    List<PositionRelation> listByPosition(Long positionId);

    /** 岗位上下级关系详情（校验公司归属）。 */
    PositionRelation getInfo(Long id);

    /** 新建关系（默认 REPORT_TO/ACTIVE；校验岗位存在、期间先后/不重叠、REPORT_TO 不成环；唯一键冲突翻译为业务异常）。 */
    PositionRelation create(PositionRelation relation, Long operatorId);

    /** 修改关系（父子岗位/关系类型/生效开始日沿用库中原值，禁改；可改失效日期、状态、备注）。 */
    PositionRelation update(PositionRelation relation, Long operatorId);

    /** 逻辑删除关系。 */
    void remove(Long id, Long operatorId);
}
