package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.material.domain.Material;
import com.bory.purchase.domain.Agreement;
import com.bory.purchase.domain.AgreementItem;
import com.bory.purchase.mapper.AgreementChangeMapper;
import com.bory.purchase.mapper.AgreementItemMapper;
import com.bory.purchase.mapper.AgreementMapper;
import com.bory.scm.supplier.service.ISupplierService;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * BORY-12-0113：采购协议保存（新增/修改）必须拒绝有效期倒挂：
 * 协议头生效日期晚于失效日期拒绝，报错带具体日期；
 * 行项目各自带有效期（缺省继承协议头）时逐行校验，报错定位到「第 N 行 + 物料编码」；
 * 行项目日期任一为空且继承后仍为空的放行（不收紧既有合法用法）。
 */
@ExtendWith(MockitoExtension.class)
class AgreementPeriodGuardTest
{
    @Mock
    private AgreementMapper agreementMapper;

    @Mock
    private AgreementItemMapper agreementItemMapper;

    @Mock
    private AgreementChangeMapper agreementChangeMapper;

    @Mock
    private com.bory.material.service.MaterialInfoFiller materialInfoFiller;

    @Mock
    private ISupplierService supplierService;

    @Mock
    private IBusinessCodeService businessCodeService;

    @InjectMocks
    private PurchaseAgreementServiceImpl agreementService;

    @BeforeAll
    static void initTableInfo()
    {
        // syncItems 使用 LambdaQueryWrapper，需要先初始化表信息
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                AgreementItem.class);
    }

    private Agreement agreement(LocalDate effective, LocalDate expiry)
    {
        Agreement agreement = new Agreement();
        agreement.setSupplierId(66L);
        agreement.setAgreementName("测试框架协议");
        agreement.setEffectiveDate(effective);
        agreement.setExpiryDate(expiry);
        return agreement;
    }

    private AgreementItem item(Long materialId, LocalDate effective, LocalDate expiry)
    {
        AgreementItem item = new AgreementItem();
        item.setMaterialId(materialId);
        item.setEffectiveDate(effective);
        item.setExpiryDate(expiry);
        return item;
    }

    private Material material(Long id, String code)
    {
        Material material = new Material();
        material.setId(id);
        material.setMaterialCode(code);
        material.setMaterialName("物料" + code);
        return material;
    }

    @Test
    void createHeaderInvertedRejectedWithConcreteDates()
    {
        // 复刻存量倒挂样本：2014-01 生效、2013-06 失效
        Agreement agreement = agreement(LocalDate.of(2014, 1, 15), LocalDate.of(2013, 6, 1));
        ServiceException ex = assertThrows(ServiceException.class, () -> agreementService.createAgreement(agreement));
        assertTrue(ex.getMessage().contains("2014-01-15"), ex.getMessage());
        assertTrue(ex.getMessage().contains("2013-06-01"), ex.getMessage());
        verify(agreementMapper, never()).insert(any(Agreement.class));
    }

    @Test
    void updateHeaderInvertedRejected()
    {
        Agreement exists = agreement(LocalDate.of(2020, 1, 1), LocalDate.of(2020, 12, 31));
        exists.setId(5L);
        exists.setStatus("DRAFT");
        when(agreementMapper.selectById(5L)).thenReturn(exists);
        Agreement updated = agreement(LocalDate.of(2021, 3, 1), LocalDate.of(2019, 12, 31));
        updated.setId(5L);
        ServiceException ex = assertThrows(ServiceException.class, () -> agreementService.updateAgreement(updated));
        assertTrue(ex.getMessage().contains("2021-03-01"), ex.getMessage());
        assertTrue(ex.getMessage().contains("2019-12-31"), ex.getMessage());
        verify(agreementMapper, never()).updateById(any(Agreement.class));
    }

    @Test
    void createValidHeaderPassesThrough()
    {
        when(businessCodeService.generate(anyString())).thenReturn("VC2024001");
        Agreement agreement = agreement(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31));
        agreementService.createAgreement(agreement);
        verify(agreementMapper).insert(any(Agreement.class));
    }

    @Test
    void createItemInvertedRejectedWithRowNumberAndMaterial()
    {
        when(businessCodeService.generate(anyString())).thenReturn("VC2024001");
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of(
                100L, material(100L, "M-A100"),
                200L, material(200L, "M-B200")));
        Agreement agreement = agreement(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31));
        agreement.setItems(List.of(
                item(100L, LocalDate.of(2024, 3, 1), LocalDate.of(2024, 9, 30)),
                item(200L, LocalDate.of(2025, 6, 1), LocalDate.of(2025, 1, 2))));
        ServiceException ex = assertThrows(ServiceException.class, () -> agreementService.createAgreement(agreement));
        assertTrue(ex.getMessage().contains("第 2 行"), ex.getMessage());
        assertTrue(ex.getMessage().contains("M-B200"), ex.getMessage());
        assertTrue(ex.getMessage().contains("2025-06-01"), ex.getMessage());
        assertTrue(ex.getMessage().contains("2025-01-02"), ex.getMessage());
        verify(agreementItemMapper, never()).insert(any(AgreementItem.class));
    }

    @Test
    void createItemDatesInheritHeaderAndPass()
    {
        when(businessCodeService.generate(anyString())).thenReturn("VC2024001");
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of(100L, material(100L, "M-A100")));
        Agreement agreement = agreement(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31));
        agreement.setItems(List.of(item(100L, null, null)));
        agreementService.createAgreement(agreement);
        verify(agreementItemMapper).insert(any(AgreementItem.class));
    }
}
