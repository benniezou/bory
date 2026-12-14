package com.bory.hrm.position.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.position.domain.HrPosition;

/**
 * 岗位服务（标准分页 CRUD）。
 * <p>
 * 公司归属统一来自 HrmCompanyContext；positionCode 创建后不可变更（update 强制沿用库中原值）；
 * jobLevelId 非空时须指向存在且 ACTIVE 的职级（getInfo/create/update 同口径校验）；
 * parentPositionId 非空时须存在且不得为自身。
 * create/update/remove 均以 Long operatorId 为末参（Ruling U）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public interface IPositionService
{
    /** 岗位分页（本公司 + 可选 positionName/positionCode 模糊、status 精确，按 positionCode 升序）。 */
    Page<HrPosition> selectPage(Page<HrPosition> page, HrPosition query);

    /** 岗位详情（校验公司归属；校验默认职级存在且 ACTIVE）。 */
    HrPosition getInfo(Long id);

    /** 新建岗位（编码公司内唯一；职级/上级岗位校验；status 默认 ACTIVE）。 */
    HrPosition create(HrPosition position, Long operatorId);

    /** 修改岗位（positionCode 沿用库中原值，禁改；其余业务字段可变）。 */
    HrPosition update(HrPosition position, Long operatorId);

    /** 逻辑删除岗位。 */
    void remove(Long id, Long operatorId);
}
