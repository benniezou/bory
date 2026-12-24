package com.bory.hrm.person.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Date;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.domain.Employee;
import com.bory.hrm.person.domain.EmployeeExtension;
import com.bory.hrm.person.dto.PersonDtos.EmployeeExtensionSaveDTO;
import com.bory.hrm.person.mapper.EmployeeExtensionMapper;
import com.bory.hrm.person.mapper.EmployeeMapper;
import com.bory.hrm.person.service.impl.EmployeeExtensionServiceImpl;
import com.bory.hrm.person.vo.EmployeeExtensionVo;
import com.bory.hrm.support.IdHmacSupport;

@ExtendWith(MockitoExtension.class)
class EmployeeExtensionServiceImplTest
{
    @Mock EmployeeExtensionMapper extensionMapper;
    @Mock EmployeeMapper employeeMapper;
    @Mock IdHmacSupport hmacSupport;
    @InjectMocks EmployeeExtensionServiceImpl service;

    private static Employee employee(long id)
    {
        Employee employee = new Employee();
        employee.setId(id);
        return employee;
    }

    private static EmployeeExtensionSaveDTO dto(long employeeId)
    {
        EmployeeExtensionSaveDTO dto = new EmployeeExtensionSaveDTO();
        dto.setEmployeeId(employeeId);
        dto.setEducationLevel("本科");
        dto.setBankName("工商银行");
        dto.setRemark("扩展备注");
        return dto;
    }

    @Test
    void save_whenMissingEmployeeId_shouldReject()
    {
        EmployeeExtensionSaveDTO dto = new EmployeeExtensionSaveDTO();
        ServiceException ex = assertThrows(ServiceException.class, () -> service.save(dto, 9L));
        assertEquals("员工ID不能为空", ex.getMessage());
        verifyNoInteractions(extensionMapper, employeeMapper);
    }

    @Test
    void save_whenMissingOperator_shouldReject()
    {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.save(dto(5L), null));
        assertEquals("操作人不能为空", ex.getMessage());
        verifyNoInteractions(extensionMapper, employeeMapper);
    }

    @Test
    void save_whenEmployeeMissing_shouldReject()
    {
        when(employeeMapper.selectById(5L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.save(dto(5L), 9L));
        assertEquals("员工不存在", ex.getMessage());
        verifyNoInteractions(extensionMapper);
    }

    @Test
    void save_whenNew_shouldInsertExtensionWithHmacAndAudit()
    {
        when(employeeMapper.selectById(5L)).thenReturn(employee(5L));
        when(extensionMapper.selectByEmployeeId(5L)).thenReturn(null);
        EmployeeExtensionSaveDTO dto = dto(5L);
        dto.setIdType("ID_CARD");
        dto.setIdNo("330100199001011234");
        dto.setBankAccountEncrypted("6222020200112233445");
        when(hmacSupport.hmacOrNull("330100199001011234")).thenReturn("hmac-1");
        when(extensionMapper.insertExtension(any(EmployeeExtension.class))).thenReturn(1);

        EmployeeExtension result = service.save(dto, 9L);

        assertNotNull(result.getId());
        assertEquals(Long.valueOf(5L), result.getEmployeeId());
        assertEquals("ID_CARD", result.getIdType());
        assertEquals("330100199001011234", result.getIdNoEncrypted());
        assertEquals("hmac-1", result.getIdNoHmac());
        assertEquals("本科", result.getEducationLevel());
        assertEquals("工商银行", result.getBankName());
        assertEquals("6222020200112233445", result.getBankAccountEncrypted());
        assertEquals("9", result.getCreateBy());
        assertEquals("9", result.getUpdateBy());
        assertEquals("0", result.getDelFlag());
        assertNotNull(result.getGmtCreate());
        assertNotNull(result.getGmtModified());
        verify(extensionMapper).insertExtension(result);
    }

    @Test
    void save_whenExisting_shouldUpdateAndKeepIdNoAndBankWhenBlank()
    {
        when(employeeMapper.selectById(5L)).thenReturn(employee(5L));
        EmployeeExtension existing = new EmployeeExtension();
        existing.setId(77L);
        existing.setEmployeeId(5L);
        existing.setIdType("ID_CARD");
        existing.setIdNoEncrypted("old-id-no");
        existing.setIdNoHmac("old-hmac");
        existing.setBankAccountEncrypted("old-bank");
        existing.setEducationLevel("大专");
        existing.setRemark("旧备注");
        when(extensionMapper.selectByEmployeeId(5L)).thenReturn(existing);
        when(extensionMapper.updateExtension(any(EmployeeExtension.class))).thenReturn(1);
        EmployeeExtensionSaveDTO dto = dto(5L);
        dto.setBankAccountEncrypted(null);

        EmployeeExtension result = service.save(dto, 9L);

        assertNotNull(result);
        assertEquals(Long.valueOf(77L), result.getId());
        assertEquals("old-id-no", result.getIdNoEncrypted());
        assertEquals("old-hmac", result.getIdNoHmac());
        assertEquals("old-bank", result.getBankAccountEncrypted());
        assertEquals("本科", result.getEducationLevel());
        assertEquals("扩展备注", result.getRemark());
        assertEquals("9", result.getUpdateBy());
        assertNotNull(result.getGmtModified());
        verifyNoInteractions(hmacSupport);
        verify(extensionMapper).updateExtension(result);
    }

    @Test
    void save_whenIdNoChanged_shouldRecomputeHmac()
    {
        when(employeeMapper.selectById(5L)).thenReturn(employee(5L));
        EmployeeExtension existing = new EmployeeExtension();
        existing.setId(77L);
        existing.setEmployeeId(5L);
        existing.setIdNoEncrypted("old-id-no");
        existing.setIdNoHmac("old-hmac");
        when(extensionMapper.selectByEmployeeId(5L)).thenReturn(existing);
        when(extensionMapper.updateExtension(any(EmployeeExtension.class))).thenReturn(1);
        when(hmacSupport.hmacOrNull("new-id-no")).thenReturn("new-hmac");
        EmployeeExtensionSaveDTO dto = dto(5L);
        dto.setIdNo("new-id-no");

        EmployeeExtension result = service.save(dto, 9L);

        assertEquals("new-id-no", result.getIdNoEncrypted());
        assertEquals("new-hmac", result.getIdNoHmac());
        verify(hmacSupport).hmacOrNull("new-id-no");
    }

    @Test
    void save_whenDuplicateHmac_shouldTranslateToServiceException()
    {
        when(employeeMapper.selectById(5L)).thenReturn(employee(5L));
        when(extensionMapper.selectByEmployeeId(5L)).thenReturn(null);
        when(hmacSupport.hmacOrNull("dup-id-no")).thenReturn("dup");
        when(extensionMapper.insertExtension(any(EmployeeExtension.class)))
                .thenThrow(new DuplicateKeyException("uk_hr_employee_extension_id_hmac"));
        EmployeeExtensionSaveDTO dto = dto(5L);
        dto.setIdNo("dup-id-no");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.save(dto, 9L));
        assertTrue(ex.getMessage().contains("证件号已存在"));
    }

    @Test
    void save_whenUpdateAffectsNoRow_shouldReject()
    {
        when(employeeMapper.selectById(5L)).thenReturn(employee(5L));
        EmployeeExtension existing = new EmployeeExtension();
        existing.setId(77L);
        existing.setEmployeeId(5L);
        when(extensionMapper.selectByEmployeeId(5L)).thenReturn(existing);
        when(extensionMapper.updateExtension(any(EmployeeExtension.class))).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.save(dto(5L), 9L));
        assertEquals("员工不存在", ex.getMessage());
    }

    @Test
    void save_whenAllFieldsBlankAndNoExisting_shouldReturnNullWithoutInsert()
    {
        when(employeeMapper.selectById(5L)).thenReturn(employee(5L));
        when(extensionMapper.selectByEmployeeId(5L)).thenReturn(null);
        EmployeeExtensionSaveDTO blank = new EmployeeExtensionSaveDTO();
        blank.setEmployeeId(5L);

        assertNull(service.save(blank, 9L));
        verify(extensionMapper, never()).insertExtension(any(EmployeeExtension.class));
    }

    @Test
    void get_whenAllExtensionFieldsBlank_shouldReturnNull()
    {
        EmployeeExtension projection = new EmployeeExtension();
        projection.setId(5L);
        projection.setEmployeeId(5L);
        when(extensionMapper.selectByEmployeeId(5L)).thenReturn(projection);

        assertNull(service.getByEmployeeId(5L));
    }

    @Test
    void get_whenHasNewExtensionValue_shouldReturnProjection()
    {
        EmployeeExtension projection = new EmployeeExtension();
        projection.setId(5L);
        projection.setEmployeeId(5L);
        projection.setHealthStatus("健康");
        when(extensionMapper.selectByEmployeeId(5L)).thenReturn(projection);

        assertSame(projection, service.getByEmployeeId(5L));
    }

    @Test
    void getVoByEmployeeId_shouldMaskSensitiveFields()
    {
        EmployeeExtension projection = new EmployeeExtension();
        projection.setId(5L);
        projection.setEmployeeId(5L);
        projection.setIdType("ID_CARD");
        projection.setIdNoEncrypted("330100199001011234");
        projection.setBankAccountEncrypted("6222020200112233445");
        projection.setEducationLevel("本科");
        when(extensionMapper.selectByEmployeeId(5L)).thenReturn(projection);

        EmployeeExtensionVo vo = service.getVoByEmployeeId(5L);

        assertNotNull(vo);
        assertEquals("ID_CARD", vo.getIdType());
        assertEquals("3301************34", vo.getIdNoMasked());
        assertEquals("****3445", vo.getBankAccountMasked());
        assertEquals("本科", vo.getEducationLevel());
    }

    @Test
    void get_whenMissingEmployeeId_shouldReturnNull()
    {
        assertNull(service.getByEmployeeId(null));
        verifyNoInteractions(extensionMapper, employeeMapper);
    }

    @Test
    void deleteByEmployeeId_shouldLogicalDeleteWithOperator()
    {
        service.deleteByEmployeeId(5L, 9L);

        ArgumentCaptor<Date> timeCaptor = ArgumentCaptor.forClass(Date.class);
        verify(extensionMapper).logicalDeleteByEmployeeId(eq(5L), eq("9"), timeCaptor.capture());
        assertNotNull(timeCaptor.getValue());
    }

    @Test
    void deleteByEmployeeId_whenMissingOperator_shouldReject()
    {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.deleteByEmployeeId(5L, null));
        assertEquals("操作人不能为空", ex.getMessage());
        verifyNoInteractions(extensionMapper);
    }
}
