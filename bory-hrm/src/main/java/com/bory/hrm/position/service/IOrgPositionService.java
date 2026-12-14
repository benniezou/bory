package com.bory.hrm.position.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.position.domain.HrOrgPosition;

/**
 * 组织岗位编制服务（标准分页 CRUD）。
 * <p>
 * 编制语义：某组织在 [effectiveStart, effectiveEnd) 为某岗位批准的编制人数。
 * create 校验顺序（Ruling T）：approvedHeadcount（null 视为 0）不得为负 →
 * org 必须存在且 ACTIVE 且属本公司 → 落库；唯一性不做 selectCount 预检，
 * 依赖 DB uk_org_position(org_id, position_id, effective_start)，冲突翻译为业务异常。
 * update 禁改 orgId/positionId/effectiveStart（唯一键组成），只允许
 * approvedHeadcount/warningHeadcount/effectiveEnd/status。
 * create/update/remove 均以 Long operatorId 为末参（Ruling U）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public interface IOrgPositionService
{
    /** 编制分页（本公司 + 可选 orgId/positionId/status 精确，按 effectiveStart 倒序）。 */
    Page<HrOrgPosition> selectPage(Page<HrOrgPosition> page, HrOrgPosition query);

    /** 编制详情（校验公司归属）。 */
    HrOrgPosition getInfo(Long id);

    /** 新建编制（负数拒绝 → org 存在且 ACTIVE → DB 唯一键兜底冲突翻译）。 */
    HrOrgPosition create(HrOrgPosition orgPosition, Long operatorId);

    /** 修改编制（唯一键三列冻结，只改人数与失效日期/状态）。 */
    HrOrgPosition update(HrOrgPosition orgPosition, Long operatorId);

    /** 逻辑删除编制。 */
    void remove(Long id, Long operatorId);
}
