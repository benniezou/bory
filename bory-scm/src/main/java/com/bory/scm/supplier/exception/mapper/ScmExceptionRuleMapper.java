package com.bory.scm.supplier.exception.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.exception.domain.ScmExceptionRule;

public interface ScmExceptionRuleMapper extends BaseMapper<ScmExceptionRule>
{
    @Select("SELECT * FROM scm_exception_rule WHERE rule_code = #{ruleCode} "
            + "ORDER BY version_no DESC, id DESC LIMIT 1")
    ScmExceptionRule selectLatestByCode(@Param("ruleCode") String ruleCode);
}
