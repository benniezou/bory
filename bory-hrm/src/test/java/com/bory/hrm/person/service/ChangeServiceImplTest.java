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
import com.bory.hrm.organization.domain.HrOrg;
import com.bory.hrm.organization.mapper.HrOrgMapper;
import com.bory.hrm.person.domain.HrEmployeeAssignment;
import com.bory.hrm.person.domain.HrEmployeeChange;
import com.bory.hrm.person.domain.HrEmployment;
import com.bory.hrm.person.mapper.HrEmployeeAssignmentMapper;
import com.bory.hrm.person.mapper.HrEmployeeChangeMapper;
import com.bory.hrm.person.mapper.HrEmploymentMapper;
import com.bory.hrm.person.service.impl.ChangeServiceImpl;
import com.bory.hrm.support.HrmCompanyContext;

/**
 * 人事异动执行单测（fix 轮 1：入口 FOR UPDATE 行锁、markExecuted CAS、closePrimary 四参、组织校验）。
 * <p>
 * execute 预检（存在/公司/审批/执行状态）在 try 之外直接抛错；业务失败走
 * markExecuted(FAILED, 截断后的消息) 并正常返回。执行顺序必须「先全部校验、后写库」：
 * 快照解析（startDate 必填且=生效日）→ 组织 ACTIVE + 本公司 → 用工关系 ACTIVE + 员工匹配 →
 * PRIMARY 同期重叠 → closePrimary（四参含 companyId，rows==1）→ before_snapshot → insert 新任职。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class ChangeServiceImplTest {

    @Mock HrEmployeeChangeMapper changeMapper;
    @Mock HrEmployeeAssignmentMapper assignmentMapper;
    @Mock HrEmploymentMapper employmentMapper;
    @Mock HrOrgMapper orgMapper;
    @Mock HrmCompanyContext companyContext;
    @InjectMocks ChangeServiceImpl service;

    @Test
    void execute_transferShouldClosePrimaryAndInsertNewAssignment() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrEmployeeChange change = new HrEmployeeChange();
        change.setId(31L); change.setCompanyId(1L); change.setEmployeeId(7L);
        change.setEmploymentId(3L); change.setChangeType("TRANSFER");
        change.setApprovalStatus("APPROVED"); change.setExecuteStatus("PENDING");
        change.setEffectiveDate(LocalDate.of(2027, 1, 1));
        change.setAfterSnapshot("{\"assignment\":{\"orgId\":\"12\",\"positionId\":\"5\","
                + "\"assignmentType\":\"PRIMARY\",\"startDate\":\"2027-01-01\"}}");
        // 入口 FOR UPDATE 行锁读取（company_id 守卫）
        when(changeMapper.selectByIdForUpdate(31L, 1L)).thenReturn(change);
        // 组织校验（I3）：orgId=12 存在 + ACTIVE + 本公司
        HrOrg org = new HrOrg();
        org.setId(12L); org.setCompanyId(1L); org.setStatus("ACTIVE");
        when(orgMapper.selectById(12L)).thenReturn(org);
        HrEmployment employment = new HrEmployment();
        employment.setId(3L); employment.setCompanyId(1L); employment.setEmployeeId(7L);
        employment.setEmploymentStatus("ACTIVE");
        when(employmentMapper.selectById(3L)).thenReturn(employment);
        HrEmployeeAssignment primary = new HrEmployeeAssignment();
        primary.setId(77L); primary.setAssignmentType("PRIMARY");
        primary.setStartDate(LocalDate.of(2026, 1, 1));
        when(assignmentMapper.selectActivePrimary(1L, 7L)).thenReturn(primary);
        // closePrimary 四参（含 companyId），返回 1 行才放行
        when(assignmentMapper.closePrimary(77L, 1L, LocalDate.of(2026, 12, 31), 9L)).thenReturn(1);
        // markExecuted CAS（PENDING/FAILED），返回 1 行才放行
        when(changeMapper.markExecuted(31L, 1L, "EXECUTED", null, 9L)).thenReturn(1);

        service.execute(31L, 9L);

        // 四参 closePrimary（end_date=生效日前一天，company_id 守卫）
        verify(assignmentMapper).closePrimary(77L, 1L, LocalDate.of(2026, 12, 31), 9L);
        // MP 3.5.18 的 BaseMapper 同时有 insert(T)/insert(Collection<T>) 重载，argThat 需显式类型
        verify(assignmentMapper).insert(ArgumentMatchers.<HrEmployeeAssignment>argThat(a ->
                a.getOrgId() == 12L && a.getEmploymentId() == 3L && a.getChangeId() == 31L
                        && a.getStartDate().equals(LocalDate.of(2027, 1, 1))));
        // Ruling X：markExecuted 五参（company_id 进 WHERE）
        verify(changeMapper).markExecuted(31L, 1L, "EXECUTED", null, 9L);
    }

    @Test
    void execute_whenNotApproved_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrEmployeeChange change = new HrEmployeeChange();
        change.setId(32L); change.setCompanyId(1L); change.setChangeType("TRANSFER");
        change.setApprovalStatus("DRAFT"); change.setExecuteStatus("PENDING");
        when(changeMapper.selectByIdForUpdate(32L, 1L)).thenReturn(change);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.execute(32L, 9L));
        assertTrue(ex.getMessage().contains("审批"));
        // 预检拒绝不得落任何执行状态
        verify(changeMapper, never()).markExecuted(anyLong(), anyLong(), any(), any(), any());
    }

    @Test
    void execute_transferWithoutSnapshot_shouldMarkFailed() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrEmployeeChange change = new HrEmployeeChange();
        change.setId(33L); change.setCompanyId(1L); change.setEmployeeId(7L);
        change.setChangeType("TRANSFER");
        change.setApprovalStatus("APPROVED"); change.setExecuteStatus("PENDING");
        change.setEffectiveDate(LocalDate.of(2027, 1, 1));
        change.setAfterSnapshot(null);
        when(changeMapper.selectByIdForUpdate(33L, 1L)).thenReturn(change);
        // FAILED 回写 CAS 返回 1 行（PENDING/FAILED 可推进）
        when(changeMapper.markExecuted(eq(33L), eq(1L), eq("FAILED"), contains("快照"), eq(9L))).thenReturn(1);
        service.execute(33L, 9L);
        verify(changeMapper).markExecuted(eq(33L), eq(1L), eq("FAILED"), contains("快照"), eq(9L));
    }
}
