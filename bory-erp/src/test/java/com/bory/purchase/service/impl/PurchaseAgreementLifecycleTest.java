package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.exception.ServiceException;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.purchase.domain.Agreement;
import com.bory.purchase.domain.AgreementChange;
import com.bory.purchase.mapper.AgreementChangeMapper;
import com.bory.purchase.mapper.AgreementItemMapper;
import com.bory.purchase.mapper.AgreementMapper;
import com.bory.scm.supplier.service.ISupplierService;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 采购协议生命周期（BORY-12-0154）：
 * 终止只允许 已批准/生效中/已暂停；已过期、已终止与早期状态一律拒绝；
 * 到期任务把 生效中/已暂停 且有效期已过的合约置为 EXPIRED，并逐条写 VALIDITY 变更留痕，
 * 定时任务无登录上下文，留痕申请人固定为系统（0）。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseAgreementLifecycleTest
{
    @Mock
    private AgreementMapper agreementMapper;

    @Mock
    private AgreementItemMapper agreementItemMapper;

    @Mock
    private AgreementChangeMapper agreementChangeMapper;

    @Mock
    private MaterialInfoFiller materialInfoFiller;

    @Mock
    private ISupplierService supplierService;

    @Mock
    private IBusinessCodeService businessCodeService;

    @InjectMocks
    private PurchaseAgreementServiceImpl agreementService;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, Agreement.class);
        TableInfoHelper.initTableInfo(assistant, AgreementChange.class);
    }

    @AfterEach
    void clearSecurityContext()
    {
        SecurityContextHolder.clearContext();
    }

    private Agreement agreement(Long id, String status)
    {
        Agreement agreement = new Agreement();
        agreement.setId(id);
        agreement.setAgreementNo("AG-" + id);
        agreement.setStatus(status);
        return agreement;
    }

    private void terminateRejected(String status, String expectedMessage)
    {
        when(agreementMapper.selectById(5L)).thenReturn(agreement(5L, status));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> agreementService.changeAgreementStatus(5L, "terminate", "测试终止"));
        assertTrue(ex.getMessage().contains(expectedMessage), ex.getMessage());
        verify(agreementMapper, never()).updateById(any(Agreement.class));
        verify(agreementChangeMapper, never()).insert(any(AgreementChange.class));
    }

    @Test
    void terminateRejectedWhenExpired()
    {
        terminateRejected("EXPIRED", "合约已过期，不能终止");
    }

    @Test
    void terminateRejectedWhenTerminated()
    {
        terminateRejected("TERMINATED", "合约已终止，不能重复终止");
    }

    @Test
    void terminateRejectedWhenDraft()
    {
        terminateRejected("DRAFT", "仅已批准/生效中/已暂停的合约允许终止");
    }

    @Test
    void terminateSucceedsFromApprovedWithSystemTrace()
    {
        LoginUser loginUser = new LoginUser(99L, null, null, Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
        when(agreementMapper.selectById(5L)).thenReturn(agreement(5L, "APPROVED"));
        when(businessCodeService.generate(anyString())).thenReturn("CHG-001");

        agreementService.changeAgreementStatus(5L, "terminate", "供应商退出");

        ArgumentCaptor<Agreement> update = ArgumentCaptor.forClass(Agreement.class);
        verify(agreementMapper).updateById(update.capture());
        assertEquals("TERMINATED", update.getValue().getStatus());

        ArgumentCaptor<AgreementChange> change = ArgumentCaptor.forClass(AgreementChange.class);
        verify(agreementChangeMapper).insert(change.capture());
        assertEquals("TERMINATE", change.getValue().getChangeType());
        assertEquals(99L, change.getValue().getApplyBy());
        assertTrue(change.getValue().getBeforeData().contains("APPROVED"), change.getValue().getBeforeData());
        assertTrue(change.getValue().getAfterData().contains("TERMINATED"), change.getValue().getAfterData());
    }

    @Test
    void expireOverdueFlipsActiveAndPausedToExpired()
    {
        Agreement active = agreement(1L, "ACTIVE");
        active.setExpiryDate(LocalDate.of(2024, 1, 1));
        Agreement paused = agreement(2L, "PAUSED");
        paused.setExpiryDate(LocalDate.of(2024, 6, 30));
        when(agreementMapper.selectList(any())).thenReturn(List.of(active, paused));
        when(businessCodeService.generate(anyString())).thenReturn("CHG-EXPIRE");

        assertEquals(2, agreementService.expireOverdueAgreements());

        ArgumentCaptor<Agreement> update = ArgumentCaptor.forClass(Agreement.class);
        verify(agreementMapper, times(2)).updateById(update.capture());
        assertTrue(update.getAllValues().stream().allMatch(a -> "EXPIRED".equals(a.getStatus())));

        ArgumentCaptor<AgreementChange> change = ArgumentCaptor.forClass(AgreementChange.class);
        verify(agreementChangeMapper, times(2)).insert(change.capture());
        assertTrue(change.getAllValues().stream().allMatch(c -> "VALIDITY".equals(c.getChangeType())));
        assertTrue(change.getAllValues().stream().allMatch(c -> Long.valueOf(0L).equals(c.getApplyBy())));
        assertTrue(change.getAllValues().stream()
                .allMatch(c -> c.getChangeReason() != null && c.getChangeReason().contains("自动过期")));
    }

    @Test
    void expireDoesNothingWhenNoOverdue()
    {
        when(agreementMapper.selectList(any())).thenReturn(List.of());

        assertEquals(0, agreementService.expireOverdueAgreements());
        verify(agreementMapper, never()).updateById(any(Agreement.class));
        verify(agreementChangeMapper, never()).insert(any(AgreementChange.class));
    }
}
