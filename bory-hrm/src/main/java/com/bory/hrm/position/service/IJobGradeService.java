package com.bory.hrm.position.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.position.domain.JobGrade;

public interface IJobGradeService
{
    Page<JobGrade> selectPage(Page<JobGrade> page, JobGrade query);
    JobGrade getInfo(Long id);
    JobGrade create(JobGrade grade, Long operatorId);
    JobGrade update(JobGrade grade, Long operatorId);
    void remove(Long id, Long operatorId);
}
