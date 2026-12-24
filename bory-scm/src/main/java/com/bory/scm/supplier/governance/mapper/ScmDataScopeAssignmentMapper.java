package com.bory.scm.supplier.governance.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.governance.domain.ScmDataScopeAssignment;

public interface ScmDataScopeAssignmentMapper extends BaseMapper<ScmDataScopeAssignment>
{
    @Select("SELECT * FROM scm_data_scope_assignment WHERE id = #{assignmentId} FOR UPDATE")
    ScmDataScopeAssignment selectByIdForUpdate(Long assignmentId);

    @Select("SELECT * FROM scm_data_scope_assignment WHERE principal_type = #{principalType} "
            + "AND principal_id = #{principalId} AND rule_id = #{ruleId} "
            + "AND assignment_status = 'ACTIVE' LIMIT 1")
    ScmDataScopeAssignment selectActiveByPrincipalAndRule(
            @Param("principalType") String principalType,
            @Param("principalId") String principalId,
            @Param("ruleId") Long ruleId);
}
