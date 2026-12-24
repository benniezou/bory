package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.purchase.domain.Agreement;
import com.bory.purchase.domain.AgreementChange;
import com.bory.purchase.domain.AgreementItem;
import com.bory.purchase.mapper.AgreementChangeMapper;
import com.bory.purchase.mapper.AgreementItemMapper;
import com.bory.purchase.mapper.AgreementMapper;
import com.bory.scm.supplier.service.ISupplierService;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.ObjectMapper;

/**
 * BORY-12-0154 版本链落地（无 DDL 可安全落地的半项）：
 * 新建显式落 version_no=1、parent_id=null；
 * 实质内容变更：行内 version_no+1（同行为当前版本，链通过留痕版本号串联），
 * 并写条款级前后值留痕——before_data/after_data 为 JSON 字符串，含 versionNo 与被改字段，
 * change_type 按字段归类 VALIDITY/PAYMENT/ITEMS/TERMS；无实质变化不留痕；
 * 变更原因按列宽 500 截断；状态流转留痕同样带 version_no。
 * 「新增版本行 + parent_id 回链旧行 + 旧行留档」受 uk_agreement_no 单列唯一键限制需 DDL，本批不实施。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseAgreementVersionChainTest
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

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private PurchaseAgreementServiceImpl agreementService;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, Agreement.class);
        TableInfoHelper.initTableInfo(assistant, AgreementChange.class);
        TableInfoHelper.initTableInfo(assistant, AgreementItem.class);
    }

    @BeforeEach
    void setUp()
    {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new LoginUser(99L, null, null, Set.of()), null));
    }

    @AfterEach
    void clearSecurityContext()
    {
        SecurityContextHolder.clearContext();
    }

    private Agreement existing(Long id, String status)
    {
        Agreement agreement = new Agreement();
        agreement.setId(id);
        agreement.setAgreementNo("AG-" + id);
        agreement.setStatus(status);
        agreement.setAgreementName("测试框架协议");
        agreement.setSupplierId(66L);
        agreement.setEffectiveDate(LocalDate.of(2020, 1, 1));
        agreement.setExpiryDate(LocalDate.of(2024, 12, 31));
        agreement.setCurrency("CNY");
        agreement.setPaymentTerms("MONTHLY");
        agreement.setTaxRate(new BigDecimal("13.0000"));
        agreement.setVersionNo(1);
        return agreement;
    }

    private AgreementItem item(Long materialId, String itemStatus)
    {
        AgreementItem item = new AgreementItem();
        item.setMaterialId(materialId);
        item.setItemStatus(itemStatus);
        return item;
    }

    private Material material(Long id)
    {
        Material material = new Material();
        material.setId(id);
        material.setMaterialCode("M-" + id);
        material.setMaterialName("物料" + id);
        return material;
    }

    @Test
    void createPersistsVersionOneAndNullParent()
    {
        when(businessCodeService.generate(anyString())).thenReturn("AG-NEW");

        Agreement agreement = existing(9L, "DRAFT");
        agreement.setId(null);
        // 故意预设脏版本，服务端必须覆盖
        agreement.setVersionNo(7);
        agreement.setParentId(123L);
        agreementService.createAgreement(agreement);

        ArgumentCaptor<Agreement> insert = ArgumentCaptor.forClass(Agreement.class);
        verify(agreementMapper).insert(insert.capture());
        assertEquals(Integer.valueOf(1), insert.getValue().getVersionNo());
        assertNull(insert.getValue().getParentId());
        assertEquals("DRAFT", insert.getValue().getStatus());
    }

    @Test
    void substantiveUpdateBumpsVersionInPlaceAndWritesClauseLevelTrace()
    {
        Agreement exists = existing(5L, "DRAFT");
        when(agreementMapper.selectById(5L)).thenReturn(exists);
        when(agreementItemMapper.selectList(any())).thenReturn(List.of());
        when(businessCodeService.generate(anyString())).thenReturn("CHG-1");

        Agreement updated = existing(5L, "DRAFT");
        updated.setEffectiveDate(LocalDate.of(2024, 6, 1));

        agreementService.updateAgreement(updated);

        ArgumentCaptor<Agreement> update = ArgumentCaptor.forClass(Agreement.class);
        verify(agreementMapper).updateById(update.capture());
        assertEquals(Integer.valueOf(2), update.getValue().getVersionNo());
        assertNull(update.getValue().getParentId());

        ArgumentCaptor<AgreementChange> change = ArgumentCaptor.forClass(AgreementChange.class);
        verify(agreementChangeMapper).insert(change.capture());
        AgreementChange trace = change.getValue();
        assertEquals(5L, trace.getAgreementId());
        assertEquals(99L, trace.getApplyBy());
        assertEquals("VALIDITY", trace.getChangeType());
        assertTrue(trace.getBeforeData().contains("\"versionNo\":1"), trace.getBeforeData());
        assertTrue(trace.getBeforeData().contains("2020-01-01"), trace.getBeforeData());
        assertTrue(trace.getAfterData().contains("\"versionNo\":2"), trace.getAfterData());
        assertTrue(trace.getAfterData().contains("2024-06-01"), trace.getAfterData());
        // 未改动的条款不进 diff
        assertFalse(trace.getAfterData().contains("currency"), trace.getAfterData());
        assertTrue(trace.getChangeReason().contains("有效期起"), trace.getChangeReason());
    }

    @Test
    void paymentFieldChangeClassifiedAsPayment()
    {
        Agreement exists = existing(5L, "DRAFT");
        when(agreementMapper.selectById(5L)).thenReturn(exists);
        when(agreementItemMapper.selectList(any())).thenReturn(List.of());
        when(businessCodeService.generate(anyString())).thenReturn("CHG-2");

        Agreement updated = existing(5L, "DRAFT");
        updated.setPaymentTerms("NET30");

        agreementService.updateAgreement(updated);

        ArgumentCaptor<AgreementChange> change = ArgumentCaptor.forClass(AgreementChange.class);
        verify(agreementChangeMapper).insert(change.capture());
        assertEquals("PAYMENT", change.getValue().getChangeType());
        assertTrue(change.getValue().getBeforeData().contains("MONTHLY"), change.getValue().getBeforeData());
        assertTrue(change.getValue().getAfterData().contains("NET30"), change.getValue().getAfterData());
    }

    @Test
    void otherFieldChangeClassifiedAsTerms()
    {
        Agreement exists = existing(5L, "DRAFT");
        when(agreementMapper.selectById(5L)).thenReturn(exists);
        when(agreementItemMapper.selectList(any())).thenReturn(List.of());
        when(businessCodeService.generate(anyString())).thenReturn("CHG-6");

        Agreement updated = existing(5L, "DRAFT");
        updated.setAgreementName("改名后的框架协议");

        agreementService.updateAgreement(updated);

        ArgumentCaptor<AgreementChange> change = ArgumentCaptor.forClass(AgreementChange.class);
        verify(agreementChangeMapper).insert(change.capture());
        assertEquals("TERMS", change.getValue().getChangeType());
        assertTrue(change.getValue().getBeforeData().contains("测试框架协议"), change.getValue().getBeforeData());
        assertTrue(change.getValue().getAfterData().contains("改名后的框架协议"), change.getValue().getAfterData());
    }

    @Test
    void itemScopeChangeClassifiedAsItems()
    {
        Agreement exists = existing(5L, "DRAFT");
        when(agreementMapper.selectById(5L)).thenReturn(exists);
        when(agreementItemMapper.selectList(any())).thenReturn(List.of(item(100L, "ACTIVE")));
        when(businessCodeService.generate(anyString())).thenReturn("CHG-3");
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of(100L, material(100L), 200L, material(200L)));

        Agreement updated = existing(5L, "DRAFT");
        updated.setItems(List.of(item(100L, "ACTIVE"), item(200L, "ACTIVE")));

        agreementService.updateAgreement(updated);

        ArgumentCaptor<AgreementChange> change = ArgumentCaptor.forClass(AgreementChange.class);
        verify(agreementChangeMapper).insert(change.capture());
        assertEquals("ITEMS", change.getValue().getChangeType());
        assertTrue(change.getValue().getBeforeData().contains("\"items\""), change.getValue().getBeforeData());
        assertTrue(change.getValue().getAfterData().contains("100:ACTIVE,200:ACTIVE"),
                change.getValue().getAfterData());
    }

    @Test
    void noSubstantiveChangeWritesNoTraceAndKeepsVersion()
    {
        Agreement exists = existing(5L, "DRAFT");
        when(agreementMapper.selectById(5L)).thenReturn(exists);
        when(agreementItemMapper.selectList(any())).thenReturn(List.of());

        Agreement updated = existing(5L, "DRAFT");

        agreementService.updateAgreement(updated);

        ArgumentCaptor<Agreement> update = ArgumentCaptor.forClass(Agreement.class);
        verify(agreementMapper).updateById(update.capture());
        assertEquals(Integer.valueOf(1), update.getValue().getVersionNo());
        verify(agreementChangeMapper, never()).insert(any(AgreementChange.class));
    }

    @Test
    void changeReasonTruncatedToColumnWidth()
    {
        Agreement exists = existing(5L, "DRAFT");
        when(agreementMapper.selectById(5L)).thenReturn(exists);
        when(agreementItemMapper.selectList(any())).thenReturn(List.of());
        when(businessCodeService.generate(anyString())).thenReturn("CHG-4");

        Agreement updated = existing(5L, "DRAFT");
        updated.setPaymentTerms("NET60");
        String longReason = "补签付款补充协议，".repeat(60);

        agreementService.updateAgreement(updated, longReason);

        ArgumentCaptor<AgreementChange> change = ArgumentCaptor.forClass(AgreementChange.class);
        verify(agreementChangeMapper).insert(change.capture());
        assertTrue(change.getValue().getChangeReason().length() <= 500,
                String.valueOf(change.getValue().getChangeReason().length()));
    }

    @Test
    void statusChangeTraceCarriesVersionNo()
    {
        Agreement exists = existing(5L, "APPROVED");
        exists.setExpiryDate(LocalDate.now().plusYears(1));
        exists.setVersionNo(3);
        when(agreementMapper.selectById(5L)).thenReturn(exists);
        when(agreementItemMapper.selectCount(any())).thenReturn(1L);
        when(businessCodeService.generate(anyString())).thenReturn("CHG-5");

        agreementService.changeAgreementStatus(5L, "activate", "到期启用");

        ArgumentCaptor<AgreementChange> change = ArgumentCaptor.forClass(AgreementChange.class);
        verify(agreementChangeMapper).insert(change.capture());
        assertTrue(change.getValue().getBeforeData().contains("\"versionNo\":3"), change.getValue().getBeforeData());
        assertTrue(change.getValue().getAfterData().contains("\"versionNo\":3"), change.getValue().getAfterData());
        assertTrue(change.getValue().getBeforeData().contains("APPROVED"), change.getValue().getBeforeData());
        assertTrue(change.getValue().getAfterData().contains("ACTIVE"), change.getValue().getAfterData());
    }
}
