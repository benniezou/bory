package com.bory.hrm.person.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.domain.HrEmployeeSkill;
import com.bory.hrm.person.mapper.HrEmployeeMapper;
import com.bory.hrm.person.mapper.HrEmployeeSkillMapper;
import com.bory.hrm.person.service.impl.SkillServiceImpl;
import com.bory.hrm.support.HrmCompanyContext;

/**
 * 员工技能服务单测（核验动作，Ruling AD）。
 * <p>
 * 核验盖章走 Mapper.markVerified 三参（id/companyId/operatorId）：companyId 取自
 * HrmCompanyContext，operatorId 为服务入参；成功路径需 stub 行数 1（Service 断言 rows==1）。
 * 已核验用例走 Service 预检直接拒绝，不踏 markVerified SQL。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class SkillServiceImplTest {

    @Mock HrEmployeeSkillMapper skillMapper;
    @Mock HrEmployeeMapper employeeMapper;
    @Mock HrmCompanyContext companyContext;
    @InjectMocks SkillServiceImpl service;

    @Test
    void verify_shouldStampVerifier() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrEmployeeSkill skill = new HrEmployeeSkill();
        skill.setId(5L); skill.setCompanyId(1L); skill.setVerificationStatus("PENDING");
        when(skillMapper.selectById(5L)).thenReturn(skill);
        when(skillMapper.markVerified(5L, 1L, 9L)).thenReturn(1);
        service.verify(5L, 9L);
        verify(skillMapper).markVerified(5L, 1L, 9L);
    }

    @Test
    void verify_alreadyVerified_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrEmployeeSkill skill = new HrEmployeeSkill();
        skill.setId(5L); skill.setCompanyId(1L); skill.setVerificationStatus("VERIFIED");
        when(skillMapper.selectById(5L)).thenReturn(skill);
        assertThrows(ServiceException.class, () -> service.verify(5L, 9L));
        verify(skillMapper, never()).markVerified(anyLong(), anyLong(), anyLong());
    }
}
