package com.bory.hrm.position.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.position.domain.Job;

public interface JobMapper extends BaseMapper<Job>
{
    long countPositionReferences(@Param("jobId") Long jobId);
}
