package com.bory.hrm.position.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.exception.ServiceException;
import com.bory.hrm.position.domain.Job;
import com.bory.hrm.position.domain.JobCategory;
import com.bory.hrm.position.mapper.JobCategoryMapper;
import com.bory.hrm.position.mapper.JobMapper;
import com.bory.hrm.position.service.impl.JobServiceImpl;
import com.bory.hrm.support.CompanyContext;

@ExtendWith(MockitoExtension.class)
class JobServiceImplTest
{
    @Mock private JobMapper jobMapper;
    @Mock private JobCategoryMapper jobCategoryMapper;
    @Mock private CompanyContext companyContext;
    @InjectMocks private JobServiceImpl jobService;

    @Test
    void createJob_withMissingCategory_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(jobCategoryMapper.selectById(88L)).thenReturn(null);
        Job job = new Job();
        job.setJobCode("JOB01");
        job.setJobName("工程师");
        job.setJobCategoryId(88L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> jobService.create(job, 9L));
        assertTrue(ex.getMessage().contains("职务类别"));
        verify(jobMapper, never()).insert(org.mockito.ArgumentMatchers.any(Job.class));
    }

    @Test
    void removeJob_referencedByPosition_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        Job existing = new Job();
        existing.setId(20L);
        existing.setCompanyId(1L);
        existing.setJobCategoryId(10L);
        when(jobMapper.selectById(20L)).thenReturn(existing);
        when(jobMapper.countPositionReferences(20L)).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> jobService.remove(20L, 9L));
        assertTrue(ex.getMessage().contains("岗位"));
        verify(jobMapper, never()).deleteById(org.mockito.ArgumentMatchers.any(Job.class));
    }
}
