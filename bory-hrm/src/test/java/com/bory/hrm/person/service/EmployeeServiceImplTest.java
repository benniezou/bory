package com.bory.hrm.person.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.domain.HrEmployee;
import com.bory.hrm.person.dto.HrmPersonDtos.EmployeeSaveDTO;
import com.bory.hrm.person.mapper.HrEmployeeMapper;
import com.bory.hrm.person.mapper.HrEmploymentMapper;
import com.bory.hrm.person.service.impl.EmployeeServiceImpl;
import com.bory.hrm.support.HrmCompanyContext;
import com.bory.hrm.support.HrmIdHmacSupport;
import com.bory.hrm.support.HrmNoSequenceService;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceImplTest {

    @Mock HrEmployeeMapper employeeMapper;
    // Task 8 回补：remove 的在职用工校验依赖该 Mapper，注入保持构造器完整（既有用例不触达 remove）
    @Mock HrEmploymentMapper employmentMapper;
    @Mock HrmCompanyContext companyContext;
    @Mock HrmNoSequenceService noSequenceService;
    @Mock HrmIdHmacSupport hmacSupport;
    @InjectMocks EmployeeServiceImpl service;

    private EmployeeSaveDTO dto(String category, String idNo) {
        EmployeeSaveDTO d = new EmployeeSaveDTO();
        d.setPersonCategory(category);
        d.setEmployeeName("张三");
        d.setIdNo(idNo);
        return d;
    }

    private HrEmployee existing(long id, String employeeNo, String idNoEncrypted, String idNoHmac) {
        HrEmployee e = new HrEmployee();
        e.setId(id);
        e.setCompanyId(1L);
        e.setEmployeeNo(employeeNo);
        e.setPersonCategory("EMPLOYEE");
        e.setEmployeeName("旧名");
        e.setEmployeeStatus("ACTIVE");
        e.setIdNoEncrypted(idNoEncrypted);
        e.setIdNoHmac(idNoHmac);
        return e;
    }

    @Test
    void create_shouldGenerateNoAndStoreHmac() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(noSequenceService.nextNo("EMPLOYEE")).thenReturn("E000001");
        when(hmacSupport.hmacOrNull("330100199001011234")).thenReturn("abc123");
        service.create(dto("EMPLOYEE", "330100199001011234"), 9L);
        // MP 3.5.18 的 BaseMapper 同时有 insert(T)/insert(Collection<T>) 重载，argThat 需显式类型
        verify(employeeMapper).insert(ArgumentMatchers.<HrEmployee>argThat(e ->
                "E000001".equals(e.getEmployeeNo())
                        && "abc123".equals(e.getIdNoHmac())
                        && "EMPLOYEE".equals(e.getPersonCategory())
                        && e.getCompanyId() == 1L));
    }

    @Test
    void create_laborCategory_shouldUseLaborSequence() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(noSequenceService.nextNo("LABOR")).thenReturn("L000001");
        service.create(dto("LABOR", null), 9L);
        verify(employeeMapper).insert(ArgumentMatchers.<HrEmployee>argThat(e -> "L000001".equals(e.getEmployeeNo())));
    }

    @Test
    void create_duplicateHmac_shouldTranslateToServiceException() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(noSequenceService.nextNo("EMPLOYEE")).thenReturn("E000002");
        when(hmacSupport.hmacOrNull(anyString())).thenReturn("dup");
        when(employeeMapper.insert(any(HrEmployee.class)))
                .thenThrow(new DuplicateKeyException("uk_employee_id_hmac"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(dto("EMPLOYEE", "330100199001011111"), 9L));
        assertTrue(ex.getMessage().contains("证件号已存在"));
    }

    @Test
    void update_whenIdNoChanged_shouldRecomputeHmac() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        // 现有实体需带 id/employeeNo/personCategory 非空以满足禁改字段强制沿用
        when(employeeMapper.selectById(5L)).thenReturn(existing(5L, "E000009", "old", "oldhmac"));
        when(hmacSupport.hmacOrNull("new")).thenReturn("newhmac");
        EmployeeSaveDTO d = dto("EMPLOYEE", "new");
        d.setId(5L);

        service.update(d, 9L);

        ArgumentCaptor<HrEmployee> captor = ArgumentCaptor.forClass(HrEmployee.class);
        verify(employeeMapper).updateById(captor.capture());
        assertEquals("newhmac", captor.getValue().getIdNoHmac());
        assertEquals("new", captor.getValue().getIdNoEncrypted());
        assertEquals("9", captor.getValue().getUpdateBy());
        assertEquals("E000009", captor.getValue().getEmployeeNo());
        assertEquals("EMPLOYEE", captor.getValue().getPersonCategory());
    }

    @Test
    void update_whenIdNoBlank_shouldKeepHmac() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(employeeMapper.selectById(6L)).thenReturn(existing(6L, "E000010", "330100199001011234", "keep"));
        EmployeeSaveDTO d = dto("EMPLOYEE", null);
        d.setId(6L);

        service.update(d, 9L);

        ArgumentCaptor<HrEmployee> captor = ArgumentCaptor.forClass(HrEmployee.class);
        verify(employeeMapper).updateById(captor.capture());
        assertEquals("keep", captor.getValue().getIdNoHmac());
        assertEquals("330100199001011234", captor.getValue().getIdNoEncrypted());
        // 证件号为空时不得触碰 HMAC 计算
        verifyNoInteractions(hmacSupport);
    }
}
