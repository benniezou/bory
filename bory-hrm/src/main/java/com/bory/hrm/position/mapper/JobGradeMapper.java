package com.bory.hrm.position.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.position.domain.JobGrade;

public interface JobGradeMapper extends BaseMapper<JobGrade>
{
    long countPositionReferences(@org.apache.ibatis.annotations.Param("gradeId") Long gradeId);
}
