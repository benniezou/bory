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
import com.bory.hrm.position.domain.JobGrade;
import com.bory.hrm.position.domain.JobLevel;
import com.bory.hrm.position.mapper.JobGradeMapper;
import com.bory.hrm.position.mapper.JobLevelMapper;
import com.bory.hrm.position.service.impl.JobGradeServiceImpl;
import com.bory.hrm.position.service.impl.JobLevelServiceImpl;
import com.bory.hrm.support.CompanyContext;

@ExtendWith(MockitoExtension.class)
class JobGradeAndLevelServiceImplTest
{
    @Mock private JobGradeMapper jobGradeMapper;
    @Mock private JobLevelMapper jobLevelMapper;
    @Mock private CompanyContext companyContext;
    @InjectMocks private JobGradeServiceImpl jobGradeService;
    @InjectMocks private JobLevelServiceImpl jobLevelService;

    @Test
    void removeGrade_referencedByPosition_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        JobGrade grade = new JobGrade();
        grade.setId(30L);
        grade.setCompanyId(1L);
        when(jobGradeMapper.selectById(30L)).thenReturn(grade);
        when(jobGradeMapper.countPositionReferences(30L)).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> jobGradeService.remove(30L, 9L));
        assertTrue(ex.getMessage().contains("岗位"));
        verify(jobGradeMapper, never()).deleteById(org.mockito.ArgumentMatchers.any(JobGrade.class));
    }

    @Test
    void removeLevel_referencedByPosition_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        JobLevel level = new JobLevel();
        level.setId(40L);
        level.setCompanyId(1L);
        when(jobLevelMapper.selectById(40L)).thenReturn(level);
        when(jobLevelMapper.countPositionReferences(40L)).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> jobLevelService.remove(40L, 9L));
        assertTrue(ex.getMessage().contains("岗位"));
        verify(jobLevelMapper, never()).deleteById(org.mockito.ArgumentMatchers.any(JobLevel.class));
    }
}
