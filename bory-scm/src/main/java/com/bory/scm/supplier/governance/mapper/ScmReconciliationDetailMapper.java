package com.bory.scm.supplier.governance.mapper;

import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.governance.domain.ScmReconciliationDetail;

public interface ScmReconciliationDetailMapper extends BaseMapper<ScmReconciliationDetail>
{
    @Select("SELECT COALESCE(MAX(execution_no), 0) FROM scm_reconciliation_detail WHERE task_id = #{taskId}")
    Integer selectMaxExecutionNo(Long taskId);

    @Select("SELECT * FROM scm_reconciliation_detail WHERE id = #{detailId} FOR UPDATE")
    ScmReconciliationDetail selectByIdForUpdate(Long detailId);
}
