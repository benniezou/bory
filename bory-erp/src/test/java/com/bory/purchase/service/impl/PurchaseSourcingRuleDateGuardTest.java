package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.purchase.domain.SupplierMaterial;
import com.bory.purchase.domain.SupplierSourceRule;
import com.bory.purchase.mapper.SupplierMaterialMapper;
import com.bory.purchase.mapper.SupplierSourceRuleMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 分配策略保存的日期倒挂校验（BORY-12-0112 同源补强）：
 * 策略行结束日期早于生效日期时必须整批拒绝，报错定位到行号与具体日期；
 * 日期缺省按 当天/一年后 补齐后再比较，合法数据放行。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseSourcingRuleDateGuardTest
{
    @Mock
    private SupplierMaterialMapper supplierMaterialMapper;

    @Mock
    private SupplierSourceRuleMapper supplierSourceRuleMapper;

    @InjectMocks
    private PurchaseSourcingServiceImpl sourcingService;

    @BeforeAll
    static void initTableInfo()
    {
        // saveRules 清空旧策略使用 LambdaQueryWrapper，需要先初始化表信息
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                SupplierSourceRule.class);
    }

    private SupplierSourceRule rule(Long supplyId, LocalDate effective, LocalDate expiry)
    {
        SupplierSourceRule rule = new SupplierSourceRule();
        rule.setSupplierMaterialId(supplyId);
        rule.setAllocationRate(new BigDecimal("100"));
        rule.setEffectiveDate(effective);
        rule.setExpiryDate(expiry);
        return rule;
    }

    private void supply(Long supplyId, Long materialId)
    {
        SupplierMaterial supply = new SupplierMaterial();
        supply.setId(supplyId);
        supply.setMaterialId(materialId);
        when(supplierMaterialMapper.selectById(supplyId)).thenReturn(supply);
    }

    @Test
    void invertedPeriodRejectedWithRowNumberAndDates()
    {
        supply(7L, 100L);
        SupplierSourceRule inverted = rule(7L, LocalDate.of(2026, 12, 31), LocalDate.of(2024, 1, 1));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> sourcingService.saveRules(100L, null, List.of(inverted)));
        assertTrue(ex.getMessage().contains("第 1 行"), ex.getMessage());
        assertTrue(ex.getMessage().contains("2024-01-01"), ex.getMessage());
        assertTrue(ex.getMessage().contains("2026-12-31"), ex.getMessage());
        verify(supplierSourceRuleMapper, never()).delete(any());
        verify(supplierSourceRuleMapper, never()).insert(any(SupplierSourceRule.class));
    }

    @Test
    void defaultedPeriodPassesAndIsPersisted()
    {
        supply(7L, 100L);
        SupplierSourceRule rule = rule(7L, null, null);

        sourcingService.saveRules(100L, "G1", List.of(rule));

        ArgumentCaptor<SupplierSourceRule> captor = ArgumentCaptor.forClass(SupplierSourceRule.class);
        verify(supplierSourceRuleMapper).insert(captor.capture());
        SupplierSourceRule saved = captor.getValue();
        assertEquals(100L, saved.getMaterialId());
        assertEquals("G1", saved.getAllocationGroup());
        assertTrue(saved.getEffectiveDate() != null, "缺省生效日期应补齐为当天");
        assertEquals(saved.getEffectiveDate().plusYears(1), saved.getExpiryDate());
    }
}
