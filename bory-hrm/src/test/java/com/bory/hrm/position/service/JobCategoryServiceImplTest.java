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
import com.bory.hrm.position.domain.JobCategory;
import com.bory.hrm.position.mapper.JobCategoryMapper;
import com.bory.hrm.position.service.impl.JobCategoryServiceImpl;
import com.bory.hrm.support.CompanyContext;

@ExtendWith(MockitoExtension.class)
class JobCategoryServiceImplTest
{
    @Mock private JobCategoryMapper jobCategoryMapper;
    @Mock private CompanyContext companyContext;
    @InjectMocks private JobCategoryServiceImpl jobCategoryService;

    private JobCategory existingCategory()
    {
        JobCategory c = new JobCategory();
        c.setId(10L);
        c.setCompanyId(1L);
        c.setCategoryCode("CAT01");
        c.setCategoryName("管理类");
        return c;
    }

    @Test
    void removeCategory_referencedByJob_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(jobCategoryMapper.selectById(10L)).thenReturn(existingCategory());
        when(jobCategoryMapper.countJobReferences(10L)).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> jobCategoryService.remove(10L, 9L));
        assertTrue(ex.getMessage().contains("职务"));
        verify(jobCategoryMapper, never()).deleteById(org.mockito.ArgumentMatchers.any(JobCategory.class));
    }

    @Test
    void removeCategory_referencedByPosition_shouldReject()
    {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(jobCategoryMapper.selectById(10L)).thenReturn(existingCategory());
        when(jobCategoryMapper.countJobReferences(10L)).thenReturn(0L);
        when(jobCategoryMapper.countPositionReferences(10L)).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> jobCategoryService.remove(10L, 9L));
        assertTrue(ex.getMessage().contains("岗位"));
        verify(jobCategoryMapper, never()).deleteById(org.mockito.ArgumentMatchers.any(JobCategory.class));
    }
}
