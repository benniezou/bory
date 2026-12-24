package com.bory.hrm.position.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.position.domain.JobCategory;

public interface IJobCategoryService
{
    Page<JobCategory> selectPage(Page<JobCategory> page, JobCategory query);
    JobCategory getInfo(Long id);
    JobCategory create(JobCategory category, Long operatorId);
    JobCategory update(JobCategory category, Long operatorId);
    void remove(Long id, Long operatorId);
}
