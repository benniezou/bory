package com.bory.sop.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.sop.domain.SopTrainingRecord;

/**
 * 培训事实账服务（§3.1.13，四表分离之培训层）：不判资格——资格权威在 prod_employee_skill。
 */
public interface ISopTrainingService
{
    Long record(SopTrainingRecord record, Long operatorId);

    IPage<SopTrainingRecord> page(SopTrainingRecord query, int pageNum, int pageSize);
}
