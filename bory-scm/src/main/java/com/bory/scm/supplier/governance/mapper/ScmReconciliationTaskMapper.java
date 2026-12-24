package com.bory.scm.supplier.governance.mapper;

import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.governance.domain.ScmReconciliationTask;

public interface ScmReconciliationTaskMapper extends BaseMapper<ScmReconciliationTask>
{
    @Select("SELECT * FROM scm_reconciliation_task WHERE id = #{taskId} FOR UPDATE")
    ScmReconciliationTask selectByIdForUpdate(Long taskId);
}
