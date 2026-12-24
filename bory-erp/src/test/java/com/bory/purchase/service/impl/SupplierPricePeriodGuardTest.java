package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.purchase.domain.SupplierMaterial;
import com.bory.purchase.domain.SupplierPrice;
import com.bory.purchase.mapper.AgreementItemMapper;
import com.bory.purchase.mapper.AgreementMapper;
import com.bory.purchase.mapper.SupplierMaterialMapper;
import com.bory.purchase.mapper.SupplierPriceMapper;
import com.bory.purchase.mapper.SupplierSourceRuleMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * BORY-12-0112：供应商价格保存（新增/修改）必须拒绝「生效日期晚于失效日期」的倒挂区间，
 * 报错消息带具体日期与供货关系定位；任一日期为空由既有必填校验兜底；生效=失效允许。
 */
@ExtendWith(MockitoExtension.class)
class SupplierPricePeriodGuardTest
{
    @Mock
    private SupplierMaterialMapper supplierMaterialMapper;

    @Mock
    private SupplierPriceMapper supplierPriceMapper;

    @Mock
    private SupplierSourceRuleMapper supplierSourceRuleMapper;

    @Mock
    private AgreementMapper agreementMapper;

    @Mock
    private AgreementItemMapper agreementItemMapper;

    @Mock
    private com.bory.material.service.MaterialInfoFiller materialInfoFiller;

    @Mock
    private com.bory.scm.supplier.service.ISupplierService supplierService;

    @InjectMocks
    private PurchaseSourcingServiceImpl sourcingService;

    private SupplierPrice price(LocalDate effective, LocalDate expiry)
    {
        SupplierPrice price = new SupplierPrice();
        price.setSupplierMaterialId(7L);
        price.setPrice(new BigDecimal("12.50"));
        price.setPriceType("SPOT");
        price.setMinQty(BigDecimal.ZERO);
        price.setEffectiveDate(effective);
        price.setExpiryDate(expiry);
        return price;
    }

    private SupplierMaterial qualifiedSupply()
    {
        SupplierMaterial supply = new SupplierMaterial();
        supply.setId(7L);
        supply.setQualificationStatus("QUALIFIED");
        supply.setPurchaseUom("PCS");
        return supply;
    }

    @Test
    void newPriceInvertedRejectedWithConcreteDates()
    {
        // 复刻存量倒挂样本：2006 生效、2005 失效
        SupplierPrice price = price(LocalDate.of(2006, 5, 1), LocalDate.of(2005, 3, 1));
        ServiceException ex = assertThrows(ServiceException.class, () -> sourcingService.savePrice(price));
        assertTrue(ex.getMessage().contains("2006-05-01"), ex.getMessage());
        assertTrue(ex.getMessage().contains("2005-03-01"), ex.getMessage());
        assertTrue(ex.getMessage().contains("7"), ex.getMessage());
        verify(supplierPriceMapper, never()).insert(any(SupplierPrice.class));
    }

    @Test
    void updatePriceInvertedRejected()
    {
        SupplierPrice price = price(LocalDate.of(2010, 1, 1), LocalDate.of(2007, 1, 1));
        price.setId(9L);
        ServiceException ex = assertThrows(ServiceException.class, () -> sourcingService.savePrice(price));
        assertTrue(ex.getMessage().contains("2010-01-01"), ex.getMessage());
        assertTrue(ex.getMessage().contains("2007-01-01"), ex.getMessage());
        verify(supplierPriceMapper, never()).updateById(any(SupplierPrice.class));
    }

    @Test
    void normalPeriodPassesThrough()
    {
        SupplierPrice price = price(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31));
        when(supplierMaterialMapper.selectByIdForUpdate(7L)).thenReturn(qualifiedSupply());
        when(supplierPriceMapper.selectOverlappingPrices(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of());
        sourcingService.savePrice(price);
        verify(supplierPriceMapper).insert(any(SupplierPrice.class));
    }

    @Test
    void sameDayPeriodAllowed()
    {
        // 边界：生效=失效（如 2018-08-15 ~ 2018-08-15）不算倒挂
        SupplierPrice price = price(LocalDate.of(2018, 8, 15), LocalDate.of(2018, 8, 15));
        when(supplierMaterialMapper.selectByIdForUpdate(7L)).thenReturn(qualifiedSupply());
        when(supplierPriceMapper.selectOverlappingPrices(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of());
        sourcingService.savePrice(price);
        verify(supplierPriceMapper).insert(any(SupplierPrice.class));
    }

    @Test
    void nullDatesRejectedByExistingRequiredCheck()
    {
        // 任一日期为空：沿用既有「不能为空」口径拦截，不进入倒挂判定
        SupplierPrice price = price(LocalDate.of(2024, 1, 1), null);
        ServiceException ex = assertThrows(ServiceException.class, () -> sourcingService.savePrice(price));
        assertTrue(ex.getMessage().contains("不能为空"), ex.getMessage());
        verify(supplierPriceMapper, never()).insert(any(SupplierPrice.class));
    }
}
