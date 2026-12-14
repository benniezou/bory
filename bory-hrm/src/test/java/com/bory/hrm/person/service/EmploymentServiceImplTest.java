package com.bory.hrm.person.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.domain.HrEmployee;
import com.bory.hrm.person.domain.HrEmployment;
import com.bory.hrm.person.dto.HrmPersonDtos.EmploymentSaveDTO;
import com.bory.hrm.person.mapper.HrEmployeeMapper;
import com.bory.hrm.person.mapper.HrEmploymentMapper;
import com.bory.hrm.person.service.impl.EmploymentServiceImpl;
import com.bory.hrm.support.HrmCompanyContext;
import com.bory.hrm.support.HrmNoSequenceService;

/**
 * 用工关系服务单测（E1~E4 + 期间重叠，Ruling U：create 以 Long operatorId 为末参）。
 * <p>
 * countOverlap 按 Ruling 4 为 5 参（companyId, employeeId, startDate, endDate, excludeId），
 * create 路径 excludeId 恒为 null（isNull() 桩）。
 * fix 轮 1（I1）补 endEmployment 已结束拒绝例：预检拒绝后不得触达
 * update(entity, wrapper) 写路径；涉及条件更新成功路径的用例需 stub 行数（thenReturn(1)）。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class EmploymentServiceImplTest {

    @Mock HrEmploymentMapper employmentMapper;
    @Mock HrEmployeeMapper employeeMapper;
    @Mock HrmCompanyContext companyContext;
    @Mock HrmNoSequenceService noSequenceService;
    @InjectMocks EmploymentServiceImpl service;

    private EmploymentSaveDTO dto(String type, String source, Long providerId, Long partyId) {
        EmploymentSaveDTO d = new EmploymentSaveDTO();
        d.setEmployeeId(7L); d.setEmploymentType(type); d.setSourceType(source);
        d.setProviderId(providerId); d.setSettlementPartyType("SUPPLIER");
        d.setSettlementPartyId(partyId); d.setStartDate(LocalDate.of(2026, 12, 1));
        return d;
    }

    @Test
    void create_agencyWithoutProvider_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(employeeMapper.selectById(7L)).thenReturn(activeEmployee());
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(dto("DISPATCH", "AGENCY", null, 500L), 9L));
        assertTrue(ex.getMessage().contains("劳务公司"));
    }

    @Test
    void create_overlappingPeriod_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(employeeMapper.selectById(7L)).thenReturn(activeEmployee());
        when(employmentMapper.countOverlap(eq(1L), eq(7L), any(), any(), isNull())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(dto("LABOR_CONTRACT", "DIRECT", null, 7L), 9L));
        assertTrue(ex.getMessage().contains("重叠"));
    }

    @Test
    void create_valid_shouldGenerateEmploymentNo() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(employeeMapper.selectById(7L)).thenReturn(activeEmployee());
        when(employmentMapper.countOverlap(anyLong(), anyLong(), any(), any(), isNull())).thenReturn(0L);
        when(noSequenceService.nextNo("EMPLOYMENT")).thenReturn("EM000001");
        service.create(dto("LABOR_CONTRACT", "DIRECT", null, 7L), 9L);
        // MP 3.5.18 的 BaseMapper 同时有 insert(T)/insert(Collection<T>) 重载，argThat 需显式类型
        verify(employmentMapper).insert(ArgumentMatchers.<HrEmployment>argThat(e ->
                "EM000001".equals(e.getEmploymentNo())
                        && "ACTIVE".equals(e.getEmploymentStatus())
                        && "9".equals(e.getCreateBy())
                        && e.getCompanyId() == 1L));
    }

    @Test
    void endEmployment_whenAlreadyEnded_shouldReject() {
        // I1：已 ENDED 的关系不可再次结束；预检拒绝后不得触达写路径（状态迁移只走条件更新）
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrEmployment ended = new HrEmployment();
        ended.setId(100L); ended.setCompanyId(1L); ended.setEmployeeId(7L);
        ended.setEmploymentStatus("ENDED");
        ended.setStartDate(LocalDate.of(2026, 12, 1));
        ended.setEndDate(LocalDate.of(2026, 12, 31));
        when(employmentMapper.selectById(100L)).thenReturn(ended);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.endEmployment(100L, LocalDate.of(2027, 1, 1), "个人原因", 9L));
        assertTrue(ex.getMessage().contains("可结束"));
        verify(employmentMapper, never()).update(any(HrEmployment.class), any());
    }

    private HrEmployee activeEmployee() {
        HrEmployee e = new HrEmployee();
        e.setId(7L); e.setCompanyId(1L); e.setEmployeeStatus("ACTIVE");
        return e;
    }
}
