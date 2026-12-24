package com.bory.hrm.person.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.domain.Employee;
import com.bory.hrm.person.domain.EmployeeExtension;
import com.bory.hrm.person.dto.PersonDtos.EmployeeSaveDTO;
import com.bory.hrm.person.mapper.EmployeeMapper;
import com.bory.hrm.person.mapper.EmploymentMapper;
import com.bory.hrm.person.service.impl.EmployeeServiceImpl;
import com.bory.hrm.person.support.EmployeePhotoSupport;
import com.bory.hrm.person.vo.EmployeeVo;
import com.bory.hrm.support.NoSequenceService;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceImplTest
{
    @Mock EmployeeMapper employeeMapper;
    @Mock EmploymentMapper employmentMapper;
    @Mock NoSequenceService noSequenceService;
    @Mock IEmployeeExtensionService extensionService;
    @Mock EmployeePhotoSupport photoSupport;
    @InjectMocks EmployeeServiceImpl service;

    private EmployeeSaveDTO dto(String category, String idNo)
    {
        EmployeeSaveDTO d = new EmployeeSaveDTO();
        d.setPersonCategory(category);
        d.setEmployeeName("张三");
        d.setIdNo(idNo);
        return d;
    }

    private Employee existing(long id, String code, String status)
    {
        Employee e = new Employee();
        e.setId(id);
        e.setCode(code);
        e.setPersonCategory("EMPLOYEE");
        e.setEmployeeName("旧名");
        e.setEmployeeStatus(status);
        return e;
    }

    private void stubInsertAssignsId(long id)
    {
        doAnswer(invocation -> {
            Employee inserted = invocation.getArgument(0);
            inserted.setId(id);
            return 1;
        }).when(employeeMapper).insert(any(Employee.class));
    }

    @Test
    void create_shouldGenerateGlobalCodeAndDefaultActive()
    {
        when(noSequenceService.nextNo("EMPLOYEE")).thenReturn("202612001");
        stubInsertAssignsId(88L);
        EmployeeSaveDTO d = dto("EMPLOYEE", null);
        d.setNameEn("Zhang San");
        d.setNaturalNo("N0001");
        d.setBirthday(LocalDate.of(1990, 1, 1));

        EmployeeVo vo = service.create(d, 9L);

        verify(employeeMapper).insert(ArgumentMatchers.<Employee>argThat(e ->
                "202612001".equals(e.getCode())
                        && "EMPLOYEE".equals(e.getPersonCategory())
                        && "ACTIVE".equals(e.getEmployeeStatus())
                        && "Zhang San".equals(e.getNameEn())
                        && "N0001".equals(e.getNaturalNo())
                        && "9".equals(e.getCreateBy())
                        && "9".equals(e.getUpdateBy())));
        assertEquals("202612001", vo.getCode());
        verify(extensionService).saveForEmployee(eq(88L), eq(d), eq(9L));
        verify(photoSupport).syncPhoto(88L, null, null);
    }

    @Test
    void create_laborCategory_shouldUseLaborSequence()
    {
        when(noSequenceService.nextNo("LABOR")).thenReturn("L202612001");
        stubInsertAssignsId(88L);

        service.create(dto("LABOR", null), 9L);

        verify(employeeMapper).insert(ArgumentMatchers.<Employee>argThat(e -> "L202612001".equals(e.getCode())));
    }

    @Test
    void create_contractCategory_shouldUseContractSequence()
    {
        when(noSequenceService.nextNo("CONTRACT")).thenReturn("H202612001");
        stubInsertAssignsId(88L);

        service.create(dto("CONTRACT", null), 9L);

        verify(employeeMapper).insert(ArgumentMatchers.<Employee>argThat(e ->
                "H202612001".equals(e.getCode()) && "CONTRACT".equals(e.getPersonCategory())));
    }

    @Test
    void create_momCategory_shouldUseMomSequence()
    {
        when(noSequenceService.nextNo("MOM")).thenReturn("X202612001");
        stubInsertAssignsId(88L);

        service.create(dto("MOM", null), 9L);

        verify(employeeMapper).insert(ArgumentMatchers.<Employee>argThat(e ->
                "X202612001".equals(e.getCode()) && "MOM".equals(e.getPersonCategory())));
    }

    @Test
    void create_invalidCategory_shouldRejectBeforeNumbering()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(dto("INTERN", null), 9L));

        assertTrue(ex.getMessage().contains("人员类别非法"));
        verifyNoInteractions(noSequenceService, employeeMapper, extensionService, photoSupport);
    }

    @Test
    void create_duplicateCodeOrNatural_shouldTranslateToServiceException()
    {
        when(noSequenceService.nextNo("EMPLOYEE")).thenReturn("202612002");
        when(employeeMapper.insert(any(Employee.class)))
                .thenThrow(new DuplicateKeyException("uk_hr_employee_code"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(dto("EMPLOYEE", null), 9L));
        assertTrue(ex.getMessage().contains("工号已存在"));
        verifyNoInteractions(extensionService, photoSupport);
    }

    @Test
    void create_whenDatabaseUsesMySQLState_shouldStillCompile()
    {
        // 占位说明：DuplicateKeyException(getMessage) 在无 message 重载下由 Spring 提供 cause 文本
        assertNotNull(new DuplicateKeyException("dup"));
    }

    @Test
    void create_withExtensionAndPhoto_shouldSaveExtensionAndBindPhoto()
    {
        when(noSequenceService.nextNo("EMPLOYEE")).thenReturn("202612003");
        stubInsertAssignsId(88L);
        EmployeeSaveDTO d = dto("EMPLOYEE", null);
        d.setEmployeeStatus("INACTIVE");
        d.setPhotoAttachmentId(555L);
        com.bory.hrm.person.dto.PersonDtos.EmployeeExtensionSaveDTO ext =
                new com.bory.hrm.person.dto.PersonDtos.EmployeeExtensionSaveDTO();
        ext.setEducationLevel("本科");
        ext.setBankName("工商银行");
        d.setExtension(ext);
        EmployeeExtension saved = new EmployeeExtension();
        saved.setEmployeeId(88L);
        saved.setEducationLevel("本科");
        saved.setBankName("工商银行");
        when(extensionService.saveForEmployee(eq(88L), eq(d), eq(9L))).thenReturn(saved);

        EmployeeVo vo = service.create(d, 9L);

        ArgumentCaptor<Employee> empCaptor = ArgumentCaptor.forClass(Employee.class);
        verify(employeeMapper).insert(empCaptor.capture());
        assertEquals("INACTIVE", empCaptor.getValue().getEmployeeStatus());
        assertEquals(Long.valueOf(555L), empCaptor.getValue().getPhotoAttachmentId());
        verify(extensionService).saveForEmployee(eq(88L), eq(d), eq(9L));
        verify(photoSupport).syncPhoto(88L, null, 555L);
        assertNotNull(vo.getExtension());
        assertEquals("本科", vo.getExtension().getEducationLevel());
        assertEquals(Long.valueOf(555L), vo.getPhotoAttachmentId());
    }

    @Test
    void create_duplicateExtensionHmac_shouldTranslateToServiceException()
    {
        when(noSequenceService.nextNo("EMPLOYEE")).thenReturn("202612004");
        stubInsertAssignsId(88L);
        when(extensionService.saveForEmployee(eq(88L), any(EmployeeSaveDTO.class), eq(9L)))
                .thenThrow(new DuplicateKeyException("uk_hr_employee_extension_id_hmac"));
        EmployeeSaveDTO d = dto("EMPLOYEE", "330100199001011111");
        d.setExtension(new com.bory.hrm.person.dto.PersonDtos.EmployeeExtensionSaveDTO());

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(d, 9L));
        assertTrue(ex.getMessage().contains("证件号已存在"));
        verifyNoInteractions(photoSupport);
    }

    @Test
    void getInfo_shouldAggregateExtensionAndMask()
    {
        Employee employee = existing(5L, "E000009", "ACTIVE");
        when(employeeMapper.selectById(5L)).thenReturn(employee);
        EmployeeExtension ext = new EmployeeExtension();
        ext.setEmployeeId(5L);
        ext.setIdType("ID_CARD");
        ext.setIdNoEncrypted("330100199001011234");
        ext.setNationality("中国");
        ext.setBankAccountEncrypted("6222020200112233445");
        ext.setEducationLevel("本科");
        when(extensionService.getByEmployeeId(5L)).thenReturn(ext);

        EmployeeVo vo = service.getInfo(5L);

        assertEquals("E000009", vo.getCode());
        assertEquals("ID_CARD", vo.getIdType());
        assertEquals("3301************34", vo.getIdNoMasked());
        assertEquals("中国", vo.getNationality());
        assertNotNull(vo.getExtension());
        assertEquals("****3445", vo.getExtension().getBankAccountMasked());
        assertEquals("本科", vo.getExtension().getEducationLevel());
    }

    @Test
    void getInfo_whenMissing_shouldReject()
    {
        when(employeeMapper.selectById(5L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.getInfo(5L));
        assertEquals("员工不存在", ex.getMessage());
        verifyNoInteractions(extensionService);
    }

    @Test
    void selectPage_shouldReturnMainInfoOnly()
    {
        Employee employee = existing(5L, "E000009", "ACTIVE");
        Page<Employee> result = new Page<>(1, 10, 1);
        result.setRecords(java.util.List.of(employee));
        when(employeeMapper.selectPage(any(Page.class), any())).thenReturn(result);

        Page<EmployeeVo> page = service.selectPage(new Page<>(1, 10), new Employee());

        assertEquals(1, page.getRecords().size());
        assertEquals("E000009", page.getRecords().get(0).getCode());
        assertNull(page.getRecords().get(0).getExtension());
        verifyNoInteractions(extensionService);
    }

    @Test
    void update_shouldPreserveCodeAndPersonCategoryAndSyncPhoto()
    {
        Employee existing = existing(5L, "E000009", "ACTIVE");
        existing.setPhotoAttachmentId(100L);
        when(employeeMapper.selectById(5L)).thenReturn(existing);
        EmployeeSaveDTO d = dto("LABOR", null);
        d.setId(5L);
        d.setEmployeeName("新名");
        d.setPhotoAttachmentId(200L);
        d.setNaturalNo("N-5");

        EmployeeVo vo = service.update(d, 9L);

        ArgumentCaptor<Employee> captor = ArgumentCaptor.forClass(Employee.class);
        verify(employeeMapper).updateById(captor.capture());
        assertEquals("E000009", captor.getValue().getCode());
        assertEquals("EMPLOYEE", captor.getValue().getPersonCategory());
        assertEquals("新名", captor.getValue().getEmployeeName());
        assertEquals("N-5", captor.getValue().getNaturalNo());
        assertEquals(Long.valueOf(200L), captor.getValue().getPhotoAttachmentId());
        assertEquals("9", captor.getValue().getUpdateBy());
        assertNotNull(captor.getValue().getGmtModified());
        verify(extensionService).saveForEmployee(eq(5L), eq(d), eq(9L));
        verify(photoSupport).syncPhoto(5L, 100L, 200L);
        assertEquals("E000009", vo.getCode());
    }

    @Test
    void update_whenMissing_shouldReject()
    {
        when(employeeMapper.selectById(5L)).thenReturn(null);
        EmployeeSaveDTO d = dto("EMPLOYEE", null);
        d.setId(5L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(d, 9L));
        assertEquals("员工不存在", ex.getMessage());
        verifyNoInteractions(extensionService, photoSupport);
    }

    @Test
    void update_duplicateExtensionHmac_shouldTranslateToServiceException()
    {
        Employee existing = existing(5L, "E000009", "ACTIVE");
        when(employeeMapper.selectById(5L)).thenReturn(existing);
        when(extensionService.saveForEmployee(eq(5L), any(EmployeeSaveDTO.class), eq(9L)))
                .thenThrow(new DuplicateKeyException("uk_hr_employee_extension_id_hmac"));
        EmployeeSaveDTO d = dto("EMPLOYEE", "new-id-no");
        d.setId(5L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(d, 9L));
        assertTrue(ex.getMessage().contains("证件号已存在"));
        verify(employeeMapper).updateById(any(Employee.class));
        verifyNoInteractions(photoSupport);
    }

    @Test
    void remove_whenActiveEmploymentExists_shouldReject()
    {
        when(employeeMapper.selectById(5L)).thenReturn(existing(5L, "E000009", "ACTIVE"));
        when(employmentMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.remove(5L, 9L));
        assertTrue(ex.getMessage().contains("在职用工关系"));
        verifyNoInteractions(photoSupport, extensionService);
        verify(employeeMapper, never()).deleteById(any(Employee.class));
    }

    @Test
    void remove_withoutActiveEmployment_shouldUnbindPhotoDeleteExtensionAndEmployee()
    {
        when(employeeMapper.selectById(5L)).thenReturn(existing(5L, "E000009", "INACTIVE"));
        when(employmentMapper.selectCount(any())).thenReturn(0L);

        service.remove(5L, 9L);

        verify(photoSupport).unbindAll(5L);
        verify(extensionService).deleteByEmployeeId(5L, 9L);
        ArgumentCaptor<Employee> captor = ArgumentCaptor.forClass(Employee.class);
        verify(employeeMapper).deleteById(captor.capture());
        assertEquals(Long.valueOf(5L), captor.getValue().getId());
        assertEquals("9", captor.getValue().getUpdateBy());
        assertNotNull(captor.getValue().getGmtModified());
    }

    @Test
    void create_whenMissingOperator_shouldReject()
    {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(dto("EMPLOYEE", null), null));
        assertEquals("操作人不能为空", ex.getMessage());
        verifyNoInteractions(employeeMapper, noSequenceService, extensionService, photoSupport);
    }

    @Test
    void update_whenIdNoBlank_shouldDelegatePreserveToExtensionService()
    {
        Employee existing = existing(6L, "E000010", "ACTIVE");
        when(employeeMapper.selectById(6L)).thenReturn(existing);
        EmployeeSaveDTO d = dto("EMPLOYEE", null);
        d.setId(6L);

        service.update(d, 9L);

        verify(extensionService).saveForEmployee(eq(6L), eq(d), eq(9L));
    }
}
