package com.bory.hrm.position.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.position.domain.JobLevel;

/**
 * 职级服务（标准分页 CRUD）。
 * <p>
 * 公司归属统一来自 CompanyContext；levelCode 创建后不可变更（update 强制沿用库中原值）；
 * 编制口径：create/update/remove 均以 Long operatorId 为末参（Ruling U），
 * BIGINT 审计列由服务层显式落数字串操作人（Ruling L）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public interface IJobLevelService
{
    /** 职级分页（本公司 + 可选 levelName/levelCode 模糊、status 精确，按 levelRank/id 升序）。 */
    Page<JobLevel> selectPage(Page<JobLevel> page, JobLevel query);

    /** 职级详情（校验公司归属）。 */
    JobLevel getInfo(Long id);

    /** 新建职级（编码公司内唯一，唯一冲突翻译为业务异常；status 默认 ACTIVE）。 */
    JobLevel create(JobLevel jobLevel, Long operatorId);

    /** 修改职级（levelCode 沿用库中原值，禁改；其余业务字段可变）。 */
    JobLevel update(JobLevel jobLevel, Long operatorId);

    /** 逻辑删除职级。 */
    void remove(Long id, Long operatorId);
}
