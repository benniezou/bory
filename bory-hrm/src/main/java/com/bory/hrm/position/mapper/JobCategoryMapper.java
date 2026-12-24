package com.bory.hrm.position.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.position.domain.JobCategory;

public interface JobCategoryMapper extends BaseMapper<JobCategory>
{
    long countJobReferences(@Param("categoryId") Long categoryId);
    long countPositionReferences(@Param("categoryId") Long categoryId);
}
