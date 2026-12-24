package com.bory.scm.supplier.governance.mapper;

import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.governance.domain.ScmDataRetentionPolicy;

public interface ScmDataRetentionPolicyMapper extends BaseMapper<ScmDataRetentionPolicy>
{
    @Select("SELECT COALESCE(MAX(policy_version), 0) FROM scm_data_retention_policy WHERE policy_code = #{policyCode}")
    Integer selectMaxVersionByCode(String policyCode);
}
