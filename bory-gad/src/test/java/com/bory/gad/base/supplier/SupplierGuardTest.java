package com.bory.gad.base.supplier;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.security.BankAccountCipher;
import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.base.supplier.constants.SupplierConstants;
import com.bory.gad.base.supplier.domain.Supplier;
import com.bory.gad.base.supplier.domain.SupplierBankAccount;
import com.bory.gad.base.supplier.domain.SupplierContact;
import com.bory.gad.base.supplier.dto.SupplierBankAccountUpsertRequest;
import com.bory.gad.base.supplier.dto.SupplierContactUpsertRequest;
import com.bory.gad.base.supplier.dto.SupplierStatusRequest;
import com.bory.gad.base.supplier.dto.SupplierUpsertRequest;
import com.bory.gad.base.supplier.gateway.GadSupplierGateway;
import com.bory.gad.base.supplier.mapper.GadSupplierBankAccountMapper;
import com.bory.gad.base.supplier.mapper.GadSupplierContactMapper;
import com.bory.gad.base.supplier.mapper.GadSupplierMapper;
import com.bory.gad.base.supplier.mapper.SupplierReferenceQueryMapper;
import com.bory.gad.base.supplier.service.impl.SupplierBankAccountServiceImpl;
import com.bory.gad.base.supplier.service.impl.SupplierContactServiceImpl;
import com.bory.gad.base.supplier.service.impl.SupplierServiceImpl;
import com.bory.gad.base.supplier.support.SupplierMaskSupport;
import com.bory.gad.base.supplier.vo.SupplierBankAccountVO;
import com.bory.gad.base.supplier.vo.SupplierContactVO;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vendor.gateway.SupplierContactSnapshot;
import com.bory.gad.vendor.gateway.SupplierSnapshot;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** GAD 独立供应商主档、联系人、银行账户与内部端口守卫单测。 */
class SupplierGuardTest extends BaseGuardTestBase {

    private GadSupplierMapper supplierMapper;

    private GadSupplierContactMapper contactMapper;

    private GadSupplierBankAccountMapper bankAccountMapper;

    private SupplierReferenceQueryMapper referenceMapper;

    private BusinessNumberGenerator numberGenerator;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private SupplierServiceImpl supplierService;

    private SupplierContactServiceImpl contactService;

    private SupplierBankAccountServiceImpl bankService;

    private BankAccountCipher cipher;

    @BeforeAll
    static void initTables() {
        register(Supplier.class);
        register(SupplierContact.class);
        register(SupplierBankAccount.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("gad-supplier-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }

    @BeforeEach
    void setUp() {
        supplierMapper = mock(GadSupplierMapper.class);
        contactMapper = mock(GadSupplierContactMapper.class);
        bankAccountMapper = mock(GadSupplierBankAccountMapper.class);
        referenceMapper = mock(SupplierReferenceQueryMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        cipher = new BankAccountCipher(Base64.getEncoder().encodeToString(new byte[32]));
        supplierService = new SupplierServiceImpl(supplierMapper, contactMapper, bankAccountMapper,
                referenceMapper, numberGenerator, auditTrail, idempotencyGuard);
        contactService = new SupplierContactServiceImpl(supplierMapper, contactMapper,
                auditTrail, idempotencyGuard);
        bankService = new SupplierBankAccountServiceImpl(supplierMapper, bankAccountMapper,
                referenceMapper, cipher, auditTrail, idempotencyGuard);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(referenceMapper.countEnabledCurrency(anyString())).thenReturn(1);
        when(numberGenerator.next(eq(SupplierConstants.NUMBER_RULE_SUPPLIER), isNull()))
                .thenReturn("ADM-SUP-000001");
    }

    // ------------------------------------------------------------ 主档

    private SupplierUpsertRequest supplierRequest() {
        SupplierUpsertRequest request = new SupplierUpsertRequest();
        request.setSupplierName("苏州示例供应商有限公司");
        request.setShortName("示例供应商");
        request.setSupplierType("A");
        request.setSupplierLevel("A");
        request.setCreditCode("91320500MA1TEST001");
        request.setRegisteredCapital(new java.math.BigDecimal("1000000.00"));
        request.setMaterialCategories(Arrays.asList("五金", "包材", "五金", " "));
        request.setRemark("GAD 独立主档");
        return request;
    }

    private Supplier supplier(long id, String status) {
        Supplier supplier = new Supplier();
        supplier.setId(id);
        supplier.setSupplierCode("ADM-SUP-000001");
        supplier.setSupplierName("苏州示例供应商有限公司");
        supplier.setStatus(status);
        supplier.setDelFlag("0");
        return supplier;
    }

    @Test
    void supplierCreate_generatesCodeAndDefaults() {
        when(supplierMapper.selectCount(any())).thenReturn(0L);
        doAnswer(invocation -> {
            Supplier saved = invocation.getArgument(0);
            saved.setId(101L);
            return 1;
        }).when(supplierMapper).insert(any(Supplier.class));

        String result = supplierService.create(supplierRequest(), "k");

        assertEquals("101", result);
        ArgumentCaptor<Supplier> captor = ArgumentCaptor.forClass(Supplier.class);
        verify(supplierMapper).insert(captor.capture());
        Supplier saved = captor.getValue();
        assertEquals("ADM-SUP-000001", saved.getSupplierCode());
        assertEquals(SupplierConstants.STATUS_ACTIVE, saved.getStatus());
        assertEquals("0", saved.getDelFlag());
        assertEquals("营业中", saved.getCompanyStatus());
        assertEquals("CNY", saved.getRegisteredCapitalCurrency());
        assertEquals("CNY", saved.getSettlementCurrency());
        assertEquals("ROC", saved.getCountryCode());
        assertEquals("[\"五金\",\"包材\"]", saved.getMaterialCategories());
        assertEquals(2L, saved.getCreatedBy());
        verify(auditTrail).logStatus(eq(SupplierConstants.BIZ_SUPPLIER), eq(101L),
                anyString(), isNull(), eq(SupplierConstants.STATUS_ACTIVE),
                eq(SupplierConstants.ACTION_CREATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(SupplierConstants.BIZ_SUPPLIER), eq("k"),
                anyString(), eq(101L), eq(2L));
    }

    @Test
    void supplierCreate_replaysExistingResultWithoutInsert() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(777L);
        assertEquals("777", supplierService.create(supplierRequest(), "k"));
        verify(supplierMapper, never()).insert(any(Supplier.class));
        assertNull(idempotencyGuard.findReplayResult("x", "y", "z"));
    }

    @Test
    void supplierCreate_rejectsDuplicateNameAndCreditCode() {
        when(supplierMapper.selectCount(any())).thenReturn(1L);
        ServiceException nameEx = assertThrows(ServiceException.class,
                () -> supplierService.create(supplierRequest(), "k"));
        assertTrue(nameEx.getMessage().contains("供应商名称已存在"));

        when(supplierMapper.selectCount(any())).thenReturn(0L, 1L);
        ServiceException creditEx = assertThrows(ServiceException.class,
                () -> supplierService.create(supplierRequest(), "k"));
        assertTrue(creditEx.getMessage().contains("统一社会信用代码已存在"));
        verify(supplierMapper, never()).insert(any(Supplier.class));
    }

    @Test
    void supplierCreate_validatesCurrencyAndCapital() {
        when(referenceMapper.countEnabledCurrency("USD")).thenReturn(0);
        SupplierUpsertRequest request = supplierRequest();
        request.setRegisteredCapitalCurrency("USD");
        ServiceException currencyEx = assertThrows(ServiceException.class,
                () -> supplierService.create(request, "k"));
        assertTrue(currencyEx.getMessage().contains("注册资本币种不存在或已停用"));

        SupplierUpsertRequest badCapital = supplierRequest();
        badCapital.setRegisteredCapital(new java.math.BigDecimal("1.234"));
        ServiceException capitalEx = assertThrows(ServiceException.class,
                () -> supplierService.create(badCapital, "k"));
        assertTrue(capitalEx.getMessage().contains("最多保留 2 位小数"));
    }

    @Test
    void supplierUpdate_rejectsSelfDuplicateAndStaleStatus() {
        Supplier current = supplier(101L, SupplierConstants.STATUS_ACTIVE);
        when(supplierMapper.selectOne(any())).thenReturn(current);
        when(supplierMapper.selectCount(any())).thenReturn(0L);
        when(supplierMapper.update(isNull(), any())).thenReturn(0);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> supplierService.update(101L, supplierRequest(), "k"));
        assertTrue(conflict.getMessage().contains("已被他人修改或删除"));
        verify(supplierMapper).update(isNull(), any());
    }

    @Test
    void supplierChangeStatus_allowsToggleAndRejectsSameStatus() {
        when(supplierMapper.selectOne(any())).thenReturn(supplier(101L, SupplierConstants.STATUS_ACTIVE));
        when(supplierMapper.update(isNull(), any())).thenReturn(1);
        SupplierStatusRequest request = new SupplierStatusRequest();
        request.setTargetStatus("disabled");
        request.setReason("暂停合作");
        supplierService.changeStatus(101L, request, "k");
        verify(supplierMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(SupplierConstants.BIZ_SUPPLIER), eq(101L), anyString(),
                eq(SupplierConstants.STATUS_ACTIVE), eq(SupplierConstants.STATUS_DISABLED),
                eq(SupplierConstants.ACTION_STATUS), eq(operator), eq("暂停合作"));

        SupplierStatusRequest same = new SupplierStatusRequest();
        same.setTargetStatus("ACTIVE");
        ServiceException sameEx = assertThrows(ServiceException.class,
                () -> supplierService.changeStatus(101L, same, "k"));
        assertTrue(sameEx.getMessage().contains("无需重复变更"));
    }

    @Test
    void supplierDelete_blocksWhenReferencedAndCascadesWhenClean() {
        when(supplierMapper.selectOne(any())).thenReturn(supplier(101L, SupplierConstants.STATUS_ACTIVE));
        when(referenceMapper.countBusinessReferences(101L)).thenReturn(3L);
        ServiceException refEx = assertThrows(ServiceException.class,
                () -> supplierService.delete(101L, "k"));
        assertTrue(refEx.getMessage().contains("已被业务单据引用"));
        verify(supplierMapper, never()).update(isNull(), any());

        when(referenceMapper.countBusinessReferences(101L)).thenReturn(0L);
        when(supplierMapper.update(isNull(), any())).thenReturn(1);
        supplierService.delete(101L, "k");
        verify(contactMapper).update(isNull(), any());
        verify(bankAccountMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(SupplierConstants.BIZ_SUPPLIER), eq(101L), anyString(),
                eq(SupplierConstants.STATUS_ACTIVE), eq(SupplierConstants.STATUS_DELETED),
                eq(SupplierConstants.ACTION_DELETE), eq(operator), isNull());
    }

    @Test
    void supplierOptions_onlyActiveListed() {
        when(supplierMapper.selectList(any())).thenReturn(Collections.singletonList(
                supplier(101L, SupplierConstants.STATUS_ACTIVE)));
        List<com.bory.gad.base.supplier.vo.SupplierOptionVO> options = supplierService.options();
        assertEquals(1, options.size());
        assertEquals("101", options.get(0).getId());
        assertEquals("ADM-SUP-000001", options.get(0).getSupplierCode());
    }

    // ------------------------------------------------------------ 联系人

    private SupplierContact contact(long id, long supplierId) {
        SupplierContact contact = new SupplierContact();
        contact.setId(id);
        contact.setSupplierId(supplierId);
        contact.setContactName("张三");
        contact.setMobile("13800138000");
        contact.setEmail("buyer@example.com");
        contact.setIsPrimary(0);
        contact.setContactStatus(SupplierConstants.STATUS_ACTIVE);
        return contact;
    }

    private SupplierContactUpsertRequest contactRequest() {
        SupplierContactUpsertRequest request = new SupplierContactUpsertRequest();
        request.setContactName("张三");
        request.setContactRole("purchase");
        request.setMobile("13800138000");
        request.setEmail("buyer@example.com");
        request.setIsPrimary(1);
        request.setContactStatus("ACTIVE");
        return request;
    }

    @Test
    void contactList_masksByDefaultAndShowsPlaintextOnlyWhenAllowed() {
        when(supplierMapper.selectOne(any())).thenReturn(supplier(101L, SupplierConstants.STATUS_ACTIVE));
        when(contactMapper.selectList(any())).thenReturn(Collections.singletonList(contact(201L, 101L)));

        List<SupplierContactVO> masked = contactService.list(101L, false);
        assertEquals("138****8000", masked.get(0).getMobile());
        assertEquals("bu***@example.com", masked.get(0).getEmail());

        List<SupplierContactVO> plaintext = contactService.list(101L, true);
        assertEquals("13800138000", plaintext.get(0).getMobile());
        assertEquals("buyer@example.com", plaintext.get(0).getEmail());
    }

    @Test
    void contactCreate_promotesPrimaryAndRejectsDisabledPrimary() {
        when(supplierMapper.selectOne(any())).thenReturn(supplier(101L, SupplierConstants.STATUS_ACTIVE));
        doAnswer(invocation -> {
            SupplierContact saved = invocation.getArgument(0);
            saved.setId(201L);
            return 1;
        }).when(contactMapper).insert(any(SupplierContact.class));

        String id = contactService.create(101L, contactRequest(), "k");
        assertEquals("201", id);
        verify(contactMapper).update(isNull(), any());
        ArgumentCaptor<SupplierContact> captor = ArgumentCaptor.forClass(SupplierContact.class);
        verify(contactMapper).insert(captor.capture());
        assertEquals("PURCHASE", captor.getValue().getContactRole());
        assertEquals(1, captor.getValue().getIsPrimary());

        SupplierContactUpsertRequest disabledPrimary = contactRequest();
        disabledPrimary.setContactStatus("DISABLED");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> contactService.create(101L, disabledPrimary, "k"));
        assertTrue(ex.getMessage().contains("停用的联系人不能设为主要联系人"));
    }

    @Test
    void contactUpdate_keepsStoredMobileWhenMaskedValueSubmitted() {
        when(supplierMapper.selectOne(any())).thenReturn(supplier(101L, SupplierConstants.STATUS_ACTIVE));
        when(contactMapper.selectOne(any())).thenReturn(contact(201L, 101L));
        when(contactMapper.update(isNull(), any())).thenReturn(1);
        SupplierContactUpsertRequest request = contactRequest();
        request.setIsPrimary(0);
        request.setMobile("138****8000");
        request.setEmail("bu***@example.com");

        contactService.update(101L, 201L, request, "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaUpdateWrapper<SupplierContact>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(contactMapper).update(isNull(), captor.capture());
        @SuppressWarnings("unchecked")
        List<Object> values = (List<Object>) (List<?>) new java.util.ArrayList<>(
                captor.getValue().getParamNameValuePairs().values());
        assertTrue(values.stream().anyMatch(v -> "13800138000".equals(v)));
        assertTrue(values.stream().anyMatch(v -> "buyer@example.com".equals(v)));
    }

    @Test
    void contactUpdate_rejectsForeignSupplier() {
        when(supplierMapper.selectOne(any())).thenReturn(supplier(101L, SupplierConstants.STATUS_ACTIVE));
        when(contactMapper.selectOne(any())).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> contactService.update(101L, 201L, contactRequest(), "k"));
        assertTrue(ex.getMessage().contains("联系人不存在或不属于该供应商"));
    }

    @Test
    void contactDelete_logsDeletedStatus() {
        when(supplierMapper.selectOne(any())).thenReturn(supplier(101L, SupplierConstants.STATUS_ACTIVE));
        when(contactMapper.selectOne(any())).thenReturn(contact(201L, 101L));
        when(contactMapper.update(isNull(), any())).thenReturn(1);
        contactService.delete(101L, 201L, "k");
        verify(auditTrail).logStatus(eq(SupplierConstants.BIZ_CONTACT), eq(201L), anyString(),
                eq(SupplierConstants.STATUS_ACTIVE), eq(SupplierConstants.STATUS_DELETED),
                eq(SupplierConstants.ACTION_DELETE), eq(operator), isNull());
    }

    @Test
    void maskSupport_isIdempotentAndMatchesErpSemantics() {
        assertEquals("138****8000", SupplierMaskSupport.maskMobile("13800138000"));
        assertEquals("138****8000", SupplierMaskSupport.maskMobile("138****8000"));
        assertEquals("****", SupplierMaskSupport.maskMobile("12"));
        assertEquals("bu***@example.com", SupplierMaskSupport.maskEmail("buyer@example.com"));
        assertEquals("bu***@example.com", SupplierMaskSupport.maskEmail("bu***@example.com"));
        assertEquals("***", SupplierMaskSupport.maskEmail("a"));
    }

    // ------------------------------------------------------------ 银行账户

    private SupplierBankAccount bankAccount(long id, long supplierId) {
        SupplierBankAccount account = new SupplierBankAccount();
        account.setId(id);
        account.setSupplierId(supplierId);
        account.setAccountName("苏州示例供应商有限公司");
        account.setBankName("中国银行苏州分行");
        account.setBankAccountLast4("6789");
        account.setBankAccountHash("hash-old");
        account.setBankAccountCiphertext(cipher.encrypt("6222021234566789"));
        account.setCurrency("CNY");
        account.setIsDefault(0);
        account.setAccountStatus(SupplierConstants.STATUS_ACTIVE);
        return account;
    }

    private SupplierBankAccountUpsertRequest bankRequest() {
        SupplierBankAccountUpsertRequest request = new SupplierBankAccountUpsertRequest();
        request.setAccountName("苏州示例供应商有限公司");
        request.setBankName("中国银行苏州分行");
        request.setBankBranch("园区支行");
        request.setBankAccountNo("6222 0212 3456 6789");
        request.setCurrency("CNY");
        request.setIsDefault(1);
        request.setAccountStatus("ACTIVE");
        return request;
    }

    @Test
    void bankCreate_encryptsAccountAndExposesOnlyLast4() {
        when(supplierMapper.selectOne(any())).thenReturn(supplier(101L, SupplierConstants.STATUS_ACTIVE));
        when(bankAccountMapper.selectCount(any())).thenReturn(0L);
        doAnswer(invocation -> {
            SupplierBankAccount saved = invocation.getArgument(0);
            saved.setId(301L);
            return 1;
        }).when(bankAccountMapper).insert(any(SupplierBankAccount.class));

        String id = bankService.create(101L, bankRequest(), "k");
        assertEquals("301", id);
        ArgumentCaptor<SupplierBankAccount> captor = ArgumentCaptor.forClass(SupplierBankAccount.class);
        verify(bankAccountMapper).insert(captor.capture());
        SupplierBankAccount saved = captor.getValue();
        assertEquals("6789", saved.getBankAccountLast4());
        assertEquals(64, saved.getBankAccountHash().length());
        assertNotNull(saved.getBankAccountCiphertext());
        assertEquals("6222021234566789", cipher.decrypt(saved.getBankAccountCiphertext()));
        assertFalse(new String(saved.getBankAccountCiphertext(), StandardCharsets.UTF_8)
                .contains("6222021234566789"));

        when(bankAccountMapper.selectList(any())).thenReturn(Collections.singletonList(saved));
        List<SupplierBankAccountVO> list = bankService.list(101L);
        assertEquals("**** **** 6789", list.get(0).getBankAccountMasked());
    }

    @Test
    void bankCreate_rejectsDuplicateAccountAndInactiveDefault() {
        when(supplierMapper.selectOne(any())).thenReturn(supplier(101L, SupplierConstants.STATUS_ACTIVE));
        when(bankAccountMapper.selectCount(any())).thenReturn(1L);
        ServiceException dup = assertThrows(ServiceException.class,
                () -> bankService.create(101L, bankRequest(), "k"));
        assertTrue(dup.getMessage().contains("已存在相同银行账号"));

        SupplierBankAccountUpsertRequest inactiveDefault = bankRequest();
        inactiveDefault.setAccountStatus("DISABLED");
        ServiceException disabled = assertThrows(ServiceException.class,
                () -> bankService.create(101L, inactiveDefault, "k"));
        assertTrue(disabled.getMessage().contains("停用的银行账户不能设为默认账户"));
    }

    @Test
    void bankUpdate_keepsAccountWhenBlankAndRejectsInactiveDefault() {
        when(supplierMapper.selectOne(any())).thenReturn(supplier(101L, SupplierConstants.STATUS_ACTIVE));
        when(bankAccountMapper.selectOne(any())).thenReturn(bankAccount(301L, 101L));
        when(bankAccountMapper.update(isNull(), any())).thenReturn(1);

        SupplierBankAccountUpsertRequest keepNo = bankRequest();
        keepNo.setBankAccountNo("   ");
        keepNo.setIsDefault(0);
        bankService.update(101L, 301L, keepNo, "k");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaUpdateWrapper<SupplierBankAccount>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(bankAccountMapper).update(isNull(), captor.capture());
        String sqlSet = captor.getValue().getSqlSet();
        assertNotNull(sqlSet);
        assertFalse(sqlSet.contains("bank_account_hash"));

        SupplierBankAccountUpsertRequest inactiveDefault = bankRequest();
        inactiveDefault.setAccountStatus("DISABLED");
        inactiveDefault.setIsDefault(1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> bankService.update(101L, 301L, inactiveDefault, "k"));
        assertTrue(ex.getMessage().contains("停用的银行账户不能设为默认账户"));
    }

    @Test
    void bankChangeDefault_clearsOthersAndSetsTarget() {
        when(supplierMapper.selectOne(any())).thenReturn(supplier(101L, SupplierConstants.STATUS_ACTIVE));
        when(bankAccountMapper.selectOne(any())).thenReturn(bankAccount(301L, 101L));
        when(bankAccountMapper.update(isNull(), any())).thenReturn(1);
        bankService.changeDefault(101L, 301L, "k");
        verify(bankAccountMapper, org.mockito.Mockito.times(2)).update(isNull(), any());
        verify(auditTrail).logStatus(eq(SupplierConstants.BIZ_BANK_ACCOUNT), eq(301L), anyString(),
                eq(SupplierConstants.STATUS_ACTIVE), eq(SupplierConstants.STATUS_ACTIVE),
                eq(SupplierConstants.ACTION_SET_DEFAULT), eq(operator), isNull());
    }

    @Test
    void bankChangeDefault_rejectsAlreadyDefault() {
        when(supplierMapper.selectOne(any())).thenReturn(supplier(101L, SupplierConstants.STATUS_ACTIVE));
        SupplierBankAccount alreadyDefault = bankAccount(301L, 101L);
        alreadyDefault.setIsDefault(1);
        when(bankAccountMapper.selectOne(any())).thenReturn(alreadyDefault);
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> bankService.changeDefault(101L, 301L, "k2"));
        assertTrue(ex.getMessage().contains("已是默认账户"));
        verify(bankAccountMapper, never()).update(isNull(), any());
    }

    @Test
    void bankDelete_logsDeletedStatus() {
        when(supplierMapper.selectOne(any())).thenReturn(supplier(101L, SupplierConstants.STATUS_ACTIVE));
        when(bankAccountMapper.selectOne(any())).thenReturn(bankAccount(301L, 101L));
        when(bankAccountMapper.update(isNull(), any())).thenReturn(1);
        bankService.delete(101L, 301L, "k");
        verify(auditTrail).logStatus(eq(SupplierConstants.BIZ_BANK_ACCOUNT), eq(301L), anyString(),
                eq(SupplierConstants.STATUS_ACTIVE), eq(SupplierConstants.STATUS_DELETED),
                eq(SupplierConstants.ACTION_DELETE), eq(operator), isNull());
    }

    // ------------------------------------------------------------ Gateway

    @Test
    void gateway_mapsActiveSupplierAndContactOnly() {
        GadSupplierGateway gateway = new GadSupplierGateway(supplierMapper, contactMapper);
        Supplier active = supplier(101L, SupplierConstants.STATUS_ACTIVE);
        active.setTaxpayerId("TAX-001");
        active.setCreditCode("CREDIT-001");
        when(supplierMapper.selectOne(any())).thenReturn(active);

        SupplierSnapshot snapshot = gateway.getSupplier(101L);
        assertNotNull(snapshot);
        assertEquals("ADM-SUP-000001", snapshot.getSupplierCode());
        assertEquals("TAX-001", snapshot.getTaxNo());
        assertTrue(snapshot.isActive());

        Supplier disabled = supplier(102L, SupplierConstants.STATUS_DISABLED);
        when(supplierMapper.selectOne(any())).thenReturn(disabled);
        assertNull(gateway.getSupplier(102L));
        assertNull(gateway.getSupplier(null));

        SupplierContact activeContact = contact(201L, 101L);
        when(contactMapper.selectOne(any())).thenReturn(activeContact);
        SupplierContactSnapshot contactSnapshot = gateway.getContact(101L, 201L);
        assertNotNull(contactSnapshot);
        assertEquals(201L, contactSnapshot.getContactId());
        assertEquals("13800138000", contactSnapshot.getMobile());
        assertTrue(contactSnapshot.isActive());

        SupplierContact disabledContact = contact(202L, 101L);
        disabledContact.setContactStatus(SupplierConstants.STATUS_DISABLED);
        when(contactMapper.selectOne(any())).thenReturn(disabledContact);
        assertNull(gateway.getContact(101L, 202L));
        assertNull(gateway.getContact(101L, null));
    }

    @Test
    void supplierDetail_exposesMaterialCategoriesAsList() {
        Supplier active = supplier(101L, SupplierConstants.STATUS_ACTIVE);
        active.setMaterialCategories("[\"五金\",\"包材\"]");
        when(supplierMapper.selectOne(any())).thenReturn(active);
        assertEquals(Arrays.asList("五金", "包材"), supplierService.detail(101L).getMaterialCategories());
        when(supplierMapper.selectOne(any())).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> supplierService.detail(101L));
        assertTrue(ex.getMessage().contains("供应商不存在或已删除"));
    }
}
