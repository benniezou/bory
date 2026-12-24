package com.bory.hrm.position.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.position.domain.Job;

public interface IJobService
{
    Page<Job> selectPage(Page<Job> page, Job query);
    Job getInfo(Long id);
    Job create(Job job, Long operatorId);
    Job update(Job job, Long operatorId);
    void remove(Long id, Long operatorId);
}
