package com.bory.scm.supplier.bank.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankAccount;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankAccountVersion;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankChange;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankChangeReview;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankControl;
import com.bory.scm.supplier.bank.dto.ScmSupplierBankDtos;
import com.bory.scm.supplier.bank.mapper.ScmSupplierBankAccountMapper;
import com.bory.scm.supplier.bank.mapper.ScmSupplierBankAccountVersionMapper;
import com.bory.scm.supplier.bank.mapper.ScmSupplierBankChangeMapper;
import com.bory.scm.supplier.bank.mapper.ScmSupplierBankChangeReviewMapper;
import com.bory.scm.supplier.bank.mapper.ScmSupplierBankControlMapper;
import com.bory.scm.supplier.bank.service.impl.ScmSupplierBankServiceImpl;
import com.bory.scm.supplier.bank.support.SupplierBankAccountCipher;
import com.bory.scm.supplier.bank.vo.ScmSupplierBankVOs.AccountVO;
import com.bory.scm.supplier.bank.vo.ScmSupplierBankVOs.ChangeVO;
import com.bory.scm.supplier.bank.vo.ScmSupplierBankVOs.ReviewVO;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;

class ScmSupplierBankServiceImplTest
{
    private static final String KEY = Base64.getEncoder()
            .encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));
    private static final String ACCOUNT_NO = "6222020200001234";
    private static final String ACCOUNT_NO_2 = "6222020200009999";

    private ScmSupplierBankAccountMapper accountMapper;
    private ScmSupplierBankAccountVersionMapper versionMapper;
    private ScmSupplierBankChangeMapper changeMapper;
    private ScmSupplierBankChangeReviewMapper reviewMapper;
    private ScmSupplierBankControlMapper controlMapper;
    private ScmSupplierMapper supplierMapper;
    private ScmNumberService numberService;
    private SupplierBankAccountCipher cipher;
    private ScmSupplierBankServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScmSupplierBankAccount.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierBankAccountVersion.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierBankChange.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierBankChangeReview.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierBankControl.class);
        accountMapper = mock(ScmSupplierBankAccountMapper.class);
        versionMapper = mock(ScmSupplierBankAccountVersionMapper.class);
        changeMapper = mock(ScmSupplierBankChangeMapper.class);
        reviewMapper = mock(ScmSupplierBankChangeReviewMapper.class);
        controlMapper = mock(ScmSupplierBankControlMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        numberService = mock(ScmNumberService.class);
        cipher = new SupplierBankAccountCipher(KEY);
        when(numberService.next(eq("SCM_SUPPLIER_BANK_CHANGE"), anyLong()))
                .thenReturn("SCM-BNK-202612-000001");
        when(numberService.next(eq("SCM_SUPPLIER_BANK_ACCOUNT"), anyLong()))
                .thenReturn("SCM-BA-202612-000001");
        service = new ScmSupplierBankServiceImpl(accountMapper, versionMapper, changeMapper, reviewMapper,
                controlMapper, supplierMapper, numberService, cipher);
    }

    @Test
    void createAddDraftCreatesPendingAccountAndEncryptedProposedVersion()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L));
        when(accountMapper.insert(any(ScmSupplierBankAccount.class))).thenReturn(1);
        when(versionMapper.insert(any(ScmSupplierBankAccountVersion.class))).thenReturn(1);
        when(changeMapper.insert(any(ScmSupplierBankChange.class))).thenReturn(1);

        ChangeVO vo = service.createChange(addRequest(10L, ACCOUNT_NO), 99L);

        ArgumentCaptor<ScmSupplierBankAccount> accountCap = ArgumentCaptor.forClass(ScmSupplierBankAccount.class);
        ArgumentCaptor<ScmSupplierBankAccountVersion> versionCap = ArgumentCaptor
                .forClass(ScmSupplierBankAccountVersion.class);
        ArgumentCaptor<ScmSupplierBankChange> changeCap = ArgumentCaptor.forClass(ScmSupplierBankChange.class);
        verify(accountMapper).insert(accountCap.capture());
        verify(versionMapper).insert(versionCap.capture());
        verify(changeMapper).insert(changeCap.capture());

        ScmSupplierBankAccount account = accountCap.getValue();
        ScmSupplierBankAccountVersion version = versionCap.getValue();
        ScmSupplierBankChange change = changeCap.getValue();
        assertNotNull(account.getId());
        assertEquals(10L, account.getSupplierId());
        assertEquals("SCM-BA-202612-000001", account.getAccountCode());
        assertEquals("PENDING", account.getAccountStatus());
        assertNull(account.getCurrentVersionId());
        assertEquals(0, account.getIsPrimary());
        assertEquals(1, account.getVersion());
        assertEquals("CORPORATE", account.getAccountType());
        assertEquals("PURCHASE_PAYMENT", account.getAccountUsage());
        assertEquals("USD", account.getCurrencyCode());
        assertEquals("US", account.getBankCountryCode());
        assertNotNull(account.getCreatedAt());
        assertNotNull(account.getUpdatedAt());

        assertEquals(account.getId(), version.getBankAccountId());
        assertEquals(1, version.getVersionNo());
        assertEquals(change.getId(), version.getCreatedFromChangeId());
        assertEquals("PENDING", version.getVersionStatus());
        assertEquals("UNVERIFIED", version.getVerificationStatus());
        assertNull(version.getVerificationCompletedAt());
        assertNull(version.getEffectiveAt());
        assertNotNull(version.getAccountNoEncrypted());
        assertFalse(version.getAccountNoEncrypted().contains(ACCOUNT_NO));
        assertEquals("****1234", version.getAccountNoMasked());
        assertEquals(cipher.hmac(ACCOUNT_NO), version.getAccountNoHmac());
        assertEquals(64, version.getAccountNoHmac().length());
        assertEquals("V1", version.getKeyVersion());
        assertNotNull(version.getCreatedAt());

        assertNotNull(change.getId());
        assertEquals("SCM-BNK-202612-000001", change.getChangeCode());
        assertEquals(10L, change.getSupplierId());
        assertNull(change.getBankAccountId());
        assertEquals("ADD", change.getChangeType());
        assertEquals("DRAFT", change.getChangeStatus());
        assertEquals(99L, change.getApplicantId());
        assertEquals(version.getId(), change.getProposedAccountVersionId());
        assertNotNull(change.getCreatedAt());
        verify(versionMapper).countBlockingByHmac(10L, cipher.hmac(ACCOUNT_NO), null);
        verify(numberService).next("SCM_SUPPLIER_BANK_ACCOUNT", account.getId());
        verify(numberService).next("SCM_SUPPLIER_BANK_CHANGE", change.getId());

        assertEquals("DRAFT", vo.changeStatus());
        assertNull(vo.bankAccountId());
        assertEquals("****1234", vo.proposedVersion().accountNoMasked());
        assertFalse(vo.proposedVersion().toString().contains(ACCOUNT_NO));
    }

    @Test
    void createAddRejectsDuplicateAccountAndInvalidPayload()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L));
        when(versionMapper.countBlockingByHmac(10L, cipher.hmac(ACCOUNT_NO), null)).thenReturn(1L);

        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.createChange(addRequest(10L, ACCOUNT_NO), 99L));
        assertTrue(duplicate.getMessage().contains("相同账号"));
        assertEquals(409, duplicate.getCode());

        assertThrows(ServiceException.class, () -> service.createChange(
                request(10L, null, "ADD", "新增账户",
                        new ScmSupplierBankDtos.AccountPayload("户名", ACCOUNT_NO, "CORPORATE",
                                "PURCHASE_PAYMENT", "US", "开户行", null, "US")), 99L));
        assertThrows(ServiceException.class, () -> service.createChange(
                request(10L, null, "ADD", "新增账户",
                        new ScmSupplierBankDtos.AccountPayload("户名", ACCOUNT_NO, "CORPORATE",
                                "PURCHASE_PAYMENT", "USD", "开户行", null, "USA")), 99L));
        assertThrows(ServiceException.class, () -> service.createChange(
                request(10L, null, "ADD", " ", null), 99L));
    }

    @Test
    void createModifyCreatesNextPendingVersionWithoutTouchingActiveVersion()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L));
        ScmSupplierBankAccount account = account(20L, 10L, "ACTIVE", 0);
        account.setCurrentVersionId(501L);
        when(accountMapper.selectByIdForUpdate(20L)).thenReturn(account);
        when(versionMapper.selectMaxVersionNo(20L)).thenReturn(1);
        when(versionMapper.insert(any(ScmSupplierBankAccountVersion.class))).thenReturn(1);
        when(changeMapper.insert(any(ScmSupplierBankChange.class))).thenReturn(1);

        ChangeVO vo = service.createChange(modifyRequest(10L, 20L, ACCOUNT_NO_2), 99L);

        ArgumentCaptor<ScmSupplierBankAccountVersion> versionCap = ArgumentCaptor
                .forClass(ScmSupplierBankAccountVersion.class);
        ArgumentCaptor<ScmSupplierBankChange> changeCap = ArgumentCaptor.forClass(ScmSupplierBankChange.class);
        verify(versionMapper).insert(versionCap.capture());
        verify(changeMapper).insert(changeCap.capture());
        ScmSupplierBankAccountVersion version = versionCap.getValue();
        ScmSupplierBankChange change = changeCap.getValue();

        assertEquals(20L, change.getBankAccountId());
        assertEquals(version.getId(), change.getProposedAccountVersionId());
        assertEquals("MODIFY", change.getChangeType());
        assertEquals("DRAFT", change.getChangeStatus());
        assertEquals(20L, version.getBankAccountId());
        assertEquals(2, version.getVersionNo());
        assertEquals(change.getId(), version.getCreatedFromChangeId());
        assertEquals("PENDING", version.getVersionStatus());
        assertEquals("UNVERIFIED", version.getVerificationStatus());
        assertEquals("****9999", version.getAccountNoMasked());
        assertEquals(cipher.hmac(ACCOUNT_NO_2), version.getAccountNoHmac());
        assertEquals("V1", version.getKeyVersion());
        assertEquals("新户名", version.getAccountName());
        verify(versionMapper).countBlockingByHmac(10L, cipher.hmac(ACCOUNT_NO_2), 20L);
        verify(accountMapper, never()).updateById(any(ScmSupplierBankAccount.class));
        assertEquals(501L, account.getCurrentVersionId());
        assertEquals("ACTIVE", account.getAccountStatus());
        assertEquals("****9999", vo.proposedVersion().accountNoMasked());
    }

    @Test
    void createModifyRejectsPrimaryCurrencyOrUsageChangeAndImmutableAccountType()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L));
        ScmSupplierBankAccount primary = account(20L, 10L, "ACTIVE", 1);
        primary.setCurrencyCode("USD");
        primary.setAccountUsage("PURCHASE_PAYMENT");
        when(accountMapper.selectByIdForUpdate(20L)).thenReturn(primary);

        ServiceException currency = assertThrows(ServiceException.class, () -> service.createChange(
                request(10L, 20L, "MODIFY", "修改账户",
                        new ScmSupplierBankDtos.AccountPayload("新户名", ACCOUNT_NO_2, "CORPORATE",
                                "PURCHASE_PAYMENT", "EUR", "开户行", null, "US")), 99L));
        assertTrue(currency.getMessage().contains("主账户"));

        ServiceException accountType = assertThrows(ServiceException.class, () -> service.createChange(
                request(10L, 20L, "MODIFY", "修改账户",
                        new ScmSupplierBankDtos.AccountPayload("新户名", ACCOUNT_NO_2, "PERSONAL",
                                "PURCHASE_PAYMENT", "USD", "开户行", null, "US")), 99L));
        assertTrue(accountType.getMessage().contains("账户类型"));
    }

    @Test
    void createExistingAccountChangesValidateAccountState()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L));
        when(changeMapper.insert(any(ScmSupplierBankChange.class))).thenReturn(1);

        ScmSupplierBankAccount suspended = account(20L, 10L, "SUSPENDED", 0);
        when(accountMapper.selectByIdForUpdate(20L)).thenReturn(suspended);
        assertThrows(ServiceException.class,
                () -> service.createChange(actionRequest(10L, 20L, "SUSPEND", "暂停账户"), 99L));

        ScmSupplierBankAccount active = account(21L, 10L, "ACTIVE", 0);
        when(accountMapper.selectByIdForUpdate(21L)).thenReturn(active);
        assertThrows(ServiceException.class,
                () -> service.createChange(actionRequest(10L, 21L, "RESTORE", "恢复账户"), 99L));

        ScmSupplierBankAccount closed = account(22L, 10L, "CLOSED", 0);
        when(accountMapper.selectByIdForUpdate(22L)).thenReturn(closed);
        assertThrows(ServiceException.class,
                () -> service.createChange(actionRequest(10L, 22L, "CLOSE", "关闭账户"), 99L));

        when(changeMapper.countInFlightByAccountId(21L, null)).thenReturn(1L);
        assertThrows(ServiceException.class,
                () -> service.createChange(actionRequest(10L, 21L, "SET_PRIMARY", "设为主账户"), 99L));

        when(changeMapper.countInFlightByAccountId(21L, null)).thenReturn(0L);
        ChangeVO vo = service.createChange(actionRequest(10L, 21L, "SET_PRIMARY", "设为主账户"), 99L);
        ArgumentCaptor<ScmSupplierBankChange> changeCap = ArgumentCaptor.forClass(ScmSupplierBankChange.class);
        verify(changeMapper, times(1)).insert(changeCap.capture());
        assertNull(changeCap.getValue().getProposedAccountVersionId());
        assertEquals(21L, changeCap.getValue().getBankAccountId());
        assertEquals("SET_PRIMARY", vo.changeType());
    }

    @Test
    void createRejectsMissingAccountAndInvalidChangeType()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L));
        assertThrows(ServiceException.class,
                () -> service.createChange(actionRequest(10L, null, "SUSPEND", "暂停账户"), 99L));
        assertThrows(ServiceException.class, () -> service.createChange(
                request(10L, null, "DELETE", "非法类型", null), 99L));
        assertThrows(ServiceException.class, () -> service.createChange(
                request(10L, null, "ADD", "缺少账户资料", null), 99L));
        ServiceException supplierNotFound = assertThrows(ServiceException.class,
                () -> service.createChange(addRequest(404L, ACCOUNT_NO), 99L));
        assertEquals(404, supplierNotFound.getCode());
    }

    @Test
    void updateDraftReplacesProposedVersionAndRejectsTypeOrStatusChange()
    {
        ScmSupplierBankChange change = change(300L, 10L, 20L, "MODIFY", "DRAFT", 800L);
        when(changeMapper.selectByIdForUpdate(300L)).thenReturn(change);
        ScmSupplierBankAccount account = account(20L, 10L, "ACTIVE", 0);
        when(accountMapper.selectByIdForUpdate(20L)).thenReturn(account);
        ScmSupplierBankAccountVersion proposed = version(800L, 20L, 2, "PENDING");
        proposed.setCreatedFromChangeId(300L);
        when(versionMapper.selectByIdForUpdate(800L)).thenReturn(proposed);

        ChangeVO vo = service.updateChange(300L, request(10L, 20L, "MODIFY", "调整账户名称",
                new ScmSupplierBankDtos.AccountPayload("更新户名", ACCOUNT_NO_2, "CORPORATE",
                        "PURCHASE_PAYMENT", "USD", "新开户行", "新支行", "US")), 99L);

        assertEquals("调整账户名称", change.getChangeReason());
        assertEquals("更新户名", proposed.getAccountName());
        assertEquals("新开户行", proposed.getBankName());
        assertEquals("新支行", proposed.getBankBranchName());
        assertEquals("****9999", proposed.getAccountNoMasked());
        assertEquals(cipher.hmac(ACCOUNT_NO_2), proposed.getAccountNoHmac());
        assertEquals("V1", proposed.getKeyVersion());
        verify(versionMapper).updateById(proposed);
        verify(versionMapper).countBlockingByHmac(10L, cipher.hmac(ACCOUNT_NO_2), 20L);
        assertEquals("****9999", vo.proposedVersion().accountNoMasked());

        ServiceException wrongType = assertThrows(ServiceException.class, () -> service.updateChange(300L,
                actionRequest(10L, 20L, "SUSPEND", "不允许改类型"), 99L));
        assertTrue(wrongType.getMessage().contains("变更类型"));

        change.setChangeStatus("SUBMITTED");
        assertThrows(ServiceException.class, () -> service.updateChange(300L, request(10L, 20L, "MODIFY",
                "已提交不可修改", new ScmSupplierBankDtos.AccountPayload("更新户名", ACCOUNT_NO_2,
                        "CORPORATE", "PURCHASE_PAYMENT", "USD", "开户行", null, "US")), 99L));
    }

    @Test
    void submitDraftMovesToSubmittedAndRechecksConflicts()
    {
        ScmSupplierBankChange change = change(300L, 10L, 20L, "MODIFY", "DRAFT", 800L);
        when(changeMapper.selectByIdForUpdate(300L)).thenReturn(change);
        ScmSupplierBankAccountVersion proposed = version(800L, 20L, 2, "PENDING");
        proposed.setAccountNoHmac(cipher.hmac(ACCOUNT_NO_2));
        when(versionMapper.selectByIdForUpdate(800L)).thenReturn(proposed);
        when(changeMapper.countInFlightByAccountId(20L, 300L)).thenReturn(0L);
        when(versionMapper.countBlockingByHmac(10L, proposed.getAccountNoHmac(), 20L)).thenReturn(0L);

        ChangeVO vo = service.submitChange(300L, 99L);

        assertEquals("SUBMITTED", change.getChangeStatus());
        assertNotNull(change.getSubmittedAt());
        assertEquals("SUBMITTED", vo.changeStatus());

        change.setChangeStatus("SUBMITTED");
        assertThrows(ServiceException.class, () -> service.submitChange(300L, 99L));

        change.setChangeStatus("DRAFT");
        when(changeMapper.countInFlightByAccountId(20L, 300L)).thenReturn(1L);
        ServiceException conflict = assertThrows(ServiceException.class, () -> service.submitChange(300L, 99L));
        assertEquals(409, conflict.getCode());
        assertTrue(conflict.getMessage().contains("待处理变更"));
    }

    @Test
    void cancelDraftCancelsProposedVersionAndClosesAddShellAccount()
    {
        ScmSupplierBankChange addChange = change(300L, 10L, null, "ADD", "DRAFT", 800L);
        when(changeMapper.selectByIdForUpdate(300L)).thenReturn(addChange);
        ScmSupplierBankAccountVersion proposed = version(800L, 400L, 1, "PENDING");
        when(versionMapper.selectByIdForUpdate(800L)).thenReturn(proposed);
        ScmSupplierBankAccount shell = account(400L, 10L, "PENDING", 0);
        when(accountMapper.selectByIdForUpdate(400L)).thenReturn(shell);

        ChangeVO vo = service.cancelChange(300L, new ScmSupplierBankDtos.ChangeActionRequest("撤回申请"), 99L);

        assertEquals("CANCELLED", addChange.getChangeStatus());
        assertEquals("CANCELLED", proposed.getVersionStatus());
        assertEquals("CLOSED", shell.getAccountStatus());
        assertEquals("CANCELLED", vo.changeStatus());
        verify(versionMapper).updateById(proposed);
        verify(accountMapper).updateById(shell);
        clearInvocations(accountMapper);

        ScmSupplierBankChange modify = change(301L, 10L, 20L, "MODIFY", "RETURNED", 801L);
        when(changeMapper.selectByIdForUpdate(301L)).thenReturn(modify);
        ScmSupplierBankAccountVersion proposedModify = version(801L, 20L, 2, "PENDING");
        when(versionMapper.selectByIdForUpdate(801L)).thenReturn(proposedModify);
        service.cancelChange(301L, null, 99L);
        assertEquals("CANCELLED", modify.getChangeStatus());
        assertEquals("CANCELLED", proposedModify.getVersionStatus());
        verify(accountMapper, never()).updateById(any(ScmSupplierBankAccount.class));

        ScmSupplierBankChange submitted = change(302L, 10L, 20L, "MODIFY", "SUBMITTED", null);
        when(changeMapper.selectByIdForUpdate(302L)).thenReturn(submitted);
        assertThrows(ServiceException.class, () -> service.cancelChange(302L, null, 99L));
    }

    @Test
    void reviewApprovedWritesAppendOnlyReviewWithoutMarkingVerified()
    {
        ScmSupplierBankChange change = change(300L, 10L, 20L, "MODIFY", "SUBMITTED", 800L);
        when(changeMapper.selectByIdForUpdate(300L)).thenReturn(change);
        ScmSupplierBankAccountVersion proposed = version(800L, 20L, 2, "PENDING");
        when(versionMapper.selectByIdForUpdate(800L)).thenReturn(proposed);

        ChangeVO vo = service.reviewChange(300L,
                new ScmSupplierBankDtos.ChangeReviewRequest("APPROVED", "资料完整"), 88L);

        ArgumentCaptor<ScmSupplierBankChangeReview> reviewCap = ArgumentCaptor
                .forClass(ScmSupplierBankChangeReview.class);
        verify(reviewMapper).insert(reviewCap.capture());
        ScmSupplierBankChangeReview review = reviewCap.getValue();
        assertNotNull(review.getId());
        assertEquals(300L, review.getBankChangeId());
        assertEquals(88L, review.getReviewerId());
        assertEquals("APPROVED", review.getReviewResult());
        assertEquals("资料完整", review.getReviewComment());
        assertNotNull(review.getReviewedAt());
        assertNotNull(review.getCreatedAt());

        assertEquals("APPROVED", change.getChangeStatus());
        assertNotNull(change.getApprovedAt());
        assertEquals("APPROVED", proposed.getVersionStatus());
        assertNotNull(proposed.getApprovedAt());
        assertEquals("UNVERIFIED", proposed.getVerificationStatus());
        assertNull(proposed.getVerificationCompletedAt());
        assertEquals("APPROVED", vo.changeStatus());
        verify(versionMapper).updateById(proposed);

        assertThrows(ServiceException.class, () -> service.reviewChange(300L,
                new ScmSupplierBankDtos.ChangeReviewRequest("APPROVED", "重复审核"), 88L));
        change.setChangeStatus("SUBMITTED");
        assertThrows(ServiceException.class, () -> service.reviewChange(300L,
                new ScmSupplierBankDtos.ChangeReviewRequest("CONFIRMED", "非法结果"), 88L));
    }

    @Test
    void returnedChangeStaysPendingAndRepeatedReviewRoundAppendsRecord()
    {
        ScmSupplierBankChange change = change(300L, 10L, 20L, "MODIFY", "SUBMITTED", 800L);
        when(changeMapper.selectByIdForUpdate(300L)).thenReturn(change);
        ScmSupplierBankAccountVersion proposed = version(800L, 20L, 2, "PENDING");
        when(versionMapper.selectByIdForUpdate(800L)).thenReturn(proposed);

        service.reviewChange(300L, new ScmSupplierBankDtos.ChangeReviewRequest("RETURNED", "补充资料"), 88L);
        assertEquals("RETURNED", change.getChangeStatus());
        assertEquals("PENDING", proposed.getVersionStatus());
        assertNull(proposed.getApprovedAt());

        change.setChangeStatus("SUBMITTED");
        service.reviewChange(300L, new ScmSupplierBankDtos.ChangeReviewRequest("REJECTED", "仍不完整"), 89L);
        assertEquals("REJECTED", change.getChangeStatus());
        assertEquals("REJECTED", proposed.getVersionStatus());
        verify(reviewMapper, times(2)).insert(any(ScmSupplierBankChangeReview.class));
    }

    @Test
    void applyAddActivatesShellAccountAndVersionWithoutMarkingVerified()
    {
        ScmSupplierBankChange change = change(300L, 10L, null, "ADD", "APPROVED", 800L);
        when(changeMapper.selectByIdForUpdate(300L)).thenReturn(change);
        ScmSupplierBankAccountVersion proposed = version(800L, 400L, 1, "APPROVED");
        proposed.setAccountName("新户名");
        proposed.setBankName("新开户行");
        proposed.setBankBranchName("新支行");
        proposed.setAccountNoMasked("****1234");
        proposed.setAccountNoHmac(cipher.hmac(ACCOUNT_NO));
        when(versionMapper.selectByIdForUpdate(800L)).thenReturn(proposed);
        ScmSupplierBankAccount shell = account(400L, 10L, "PENDING", 0);
        shell.setCurrentVersionId(null);
        when(accountMapper.selectByIdForUpdate(400L)).thenReturn(shell);
        when(versionMapper.countBlockingByHmac(10L, proposed.getAccountNoHmac(), 400L)).thenReturn(0L);

        ChangeVO vo = service.applyChange(300L, 99L);

        assertEquals("APPLIED", change.getChangeStatus());
        assertNotNull(change.getEffectiveAt());
        assertEquals("ACTIVE", proposed.getVersionStatus());
        assertNotNull(proposed.getEffectiveAt());
        assertEquals("UNVERIFIED", proposed.getVerificationStatus());
        assertNull(proposed.getVerificationCompletedAt());
        assertEquals("ACTIVE", shell.getAccountStatus());
        assertEquals(800L, shell.getCurrentVersionId());
        assertEquals(2, shell.getVersion());
        assertEquals("新户名", shell.getAccountName());
        assertEquals("新开户行", shell.getBankName());
        assertEquals("新支行", shell.getBankBranchName());
        assertEquals(0, shell.getIsPrimary());
        assertNotNull(shell.getUpdatedAt());
        verify(versionMapper).updateById(proposed);
        verify(accountMapper).updateById(shell);
        verify(changeMapper).updateById(change);
        assertEquals("APPLIED", vo.changeStatus());
    }

    @Test
    void applyAddRejectsDuplicateOrUnapprovedVersion()
    {
        ScmSupplierBankChange change = change(300L, 10L, null, "ADD", "APPROVED", 800L);
        when(changeMapper.selectByIdForUpdate(300L)).thenReturn(change);
        ScmSupplierBankAccountVersion proposed = version(800L, 400L, 1, "APPROVED");
        proposed.setAccountNoHmac(cipher.hmac(ACCOUNT_NO));
        when(versionMapper.selectByIdForUpdate(800L)).thenReturn(proposed);
        ScmSupplierBankAccount shell = account(400L, 10L, "PENDING", 0);
        shell.setCurrentVersionId(null);
        when(accountMapper.selectByIdForUpdate(400L)).thenReturn(shell);
        when(versionMapper.countBlockingByHmac(10L, proposed.getAccountNoHmac(), 400L)).thenReturn(1L);

        ServiceException duplicate = assertThrows(ServiceException.class, () -> service.applyChange(300L, 99L));
        assertEquals(409, duplicate.getCode());
        verify(changeMapper, never()).updateById(any(ScmSupplierBankChange.class));

        when(versionMapper.countBlockingByHmac(10L, proposed.getAccountNoHmac(), 400L)).thenReturn(0L);
        proposed.setVersionStatus("PENDING");
        assertThrows(ServiceException.class, () -> service.applyChange(300L, 99L));

        ScmSupplierBankChange draft = change(301L, 10L, 20L, "MODIFY", "SUBMITTED", 801L);
        when(changeMapper.selectByIdForUpdate(301L)).thenReturn(draft);
        ServiceException state = assertThrows(ServiceException.class, () -> service.applyChange(301L, 99L));
        assertTrue(state.getMessage().contains("当前状态不允许应用"));
    }

    @Test
    void applyModifySupersedesOldVersionAndUpdatesAccountWithoutDeletingHistory()
    {
        ScmSupplierBankChange change = change(300L, 10L, 20L, "MODIFY", "APPROVED", 800L);
        when(changeMapper.selectByIdForUpdate(300L)).thenReturn(change);
        ScmSupplierBankAccount account = account(20L, 10L, "ACTIVE", 0);
        account.setCurrentVersionId(501L);
        when(accountMapper.selectByIdForUpdate(20L)).thenReturn(account);
        ScmSupplierBankAccountVersion proposed = version(800L, 20L, 2, "APPROVED");
        proposed.setAccountName("新户名");
        proposed.setBankName("新开户行");
        proposed.setBankBranchName("新支行");
        proposed.setAccountNoMasked("****9999");
        proposed.setAccountNoHmac(cipher.hmac(ACCOUNT_NO_2));
        when(versionMapper.selectByIdForUpdate(800L)).thenReturn(proposed);
        ScmSupplierBankAccountVersion old = version(501L, 20L, 1, "ACTIVE");
        when(versionMapper.selectByIdForUpdate(501L)).thenReturn(old);
        when(versionMapper.countBlockingByHmac(10L, proposed.getAccountNoHmac(), 20L)).thenReturn(0L);

        service.applyChange(300L, 99L);

        assertEquals("SUPERSEDED", old.getVersionStatus());
        assertNotNull(old.getExpireAt());
        assertEquals("ACTIVE", proposed.getVersionStatus());
        assertNotNull(proposed.getEffectiveAt());
        assertEquals(800L, account.getCurrentVersionId());
        assertEquals(2, account.getVersion());
        assertEquals("新户名", account.getAccountName());
        assertEquals("新开户行", account.getBankName());
        assertEquals("新支行", account.getBankBranchName());
        assertEquals("CORPORATE", account.getAccountType());
        assertEquals("US", account.getBankCountryCode());
        assertEquals("APPLIED", change.getChangeStatus());
        verify(versionMapper).updateById(old);
        verify(versionMapper).updateById(proposed);
        verify(accountMapper).updateById(account);
        verify(changeMapper).updateById(change);
    }

    @Test
    void applySetPrimaryLocksControlAndClearsPreviousPrimary()
    {
        ScmSupplierBankChange change = change(300L, 10L, 20L, "SET_PRIMARY", "APPROVED", null);
        when(changeMapper.selectByIdForUpdate(300L)).thenReturn(change);
        ScmSupplierBankAccount target = account(20L, 10L, "ACTIVE", 0);
        ScmSupplierBankAccount oldPrimary = account(15L, 10L, "ACTIVE", 1);
        when(accountMapper.selectById(20L)).thenReturn(target);
        when(controlMapper.selectForUpdate(10L, "USD", "PURCHASE_PAYMENT")).thenReturn(control(900L, 10L, 15L, 1));
        when(accountMapper.selectByIdForUpdate(15L)).thenReturn(oldPrimary);
        when(accountMapper.selectByIdForUpdate(20L)).thenReturn(target);

        service.applyChange(300L, 99L);

        assertEquals(0, oldPrimary.getIsPrimary());
        assertEquals(1, target.getIsPrimary());
        ArgumentCaptor<ScmSupplierBankControl> controlCap = ArgumentCaptor.forClass(ScmSupplierBankControl.class);
        verify(controlMapper).updateById(controlCap.capture());
        assertEquals(20L, controlCap.getValue().getPrimaryAccountId());
        assertEquals(2, controlCap.getValue().getVersion());
        assertNotNull(controlCap.getValue().getUpdatedAt());
        assertEquals("APPLIED", change.getChangeStatus());
        verify(accountMapper).updateById(oldPrimary);
        verify(accountMapper).updateById(target);
    }

    @Test
    void applySetPrimaryRejectsInactiveOrAlreadyPrimaryAccount()
    {
        ScmSupplierBankChange change = change(300L, 10L, 20L, "SET_PRIMARY", "APPROVED", null);
        when(changeMapper.selectByIdForUpdate(300L)).thenReturn(change);
        ScmSupplierBankAccount suspended = account(20L, 10L, "SUSPENDED", 0);
        when(accountMapper.selectById(20L)).thenReturn(suspended);

        assertThrows(ServiceException.class, () -> service.applyChange(300L, 99L));

        ScmSupplierBankAccount primary = account(20L, 10L, "ACTIVE", 1);
        when(accountMapper.selectById(20L)).thenReturn(primary);
        when(controlMapper.selectForUpdate(10L, "USD", "PURCHASE_PAYMENT")).thenReturn(control(900L, 10L, 20L, 1));
        when(accountMapper.selectByIdForUpdate(20L)).thenReturn(primary);
        assertThrows(ServiceException.class, () -> service.applyChange(300L, 99L));
        verify(controlMapper, never()).updateById(any(ScmSupplierBankControl.class));
    }

    @Test
    void applySuspendAndCloseClearPrimaryControl()
    {
        ScmSupplierBankChange suspend = change(300L, 10L, 20L, "SUSPEND", "APPROVED", null);
        when(changeMapper.selectByIdForUpdate(300L)).thenReturn(suspend);
        ScmSupplierBankAccount account = account(20L, 10L, "ACTIVE", 1);
        when(accountMapper.selectById(20L)).thenReturn(account);
        ScmSupplierBankControl control = control(900L, 10L, 20L, 1);
        when(controlMapper.selectForUpdate(10L, "USD", "PURCHASE_PAYMENT")).thenReturn(control);
        when(accountMapper.selectByIdForUpdate(20L)).thenReturn(account);

        service.applyChange(300L, 99L);

        assertEquals("SUSPENDED", account.getAccountStatus());
        assertEquals(0, account.getIsPrimary());
        assertNull(control.getPrimaryAccountId());
        assertEquals(2, control.getVersion());
        assertEquals("APPLIED", suspend.getChangeStatus());

        ScmSupplierBankChange close = change(301L, 10L, 20L, "CLOSE", "APPROVED", null);
        when(changeMapper.selectByIdForUpdate(301L)).thenReturn(close);
        account.setAccountStatus("ACTIVE");
        account.setIsPrimary(1);
        when(accountMapper.selectById(20L)).thenReturn(account);
        when(accountMapper.selectByIdForUpdate(20L)).thenReturn(account);

        service.applyChange(301L, 99L);

        assertEquals("CLOSED", account.getAccountStatus());
        assertEquals(0, account.getIsPrimary());
        assertNull(control.getPrimaryAccountId());
        assertEquals("APPLIED", close.getChangeStatus());
    }

    @Test
    void applyRestoreRequiresSuspendedAccountAndKeepsNonPrimary()
    {
        ScmSupplierBankChange restore = change(300L, 10L, 20L, "RESTORE", "APPROVED", null);
        when(changeMapper.selectByIdForUpdate(300L)).thenReturn(restore);
        ScmSupplierBankAccount account = account(20L, 10L, "SUSPENDED", 0);
        when(accountMapper.selectByIdForUpdate(20L)).thenReturn(account);

        service.applyChange(300L, 99L);

        assertEquals("ACTIVE", account.getAccountStatus());
        assertEquals(0, account.getIsPrimary());
        assertEquals(2, account.getVersion());
        assertEquals("APPLIED", restore.getChangeStatus());

        ScmSupplierBankChange secondRestore = change(301L, 10L, 20L, "RESTORE", "APPROVED", null);
        when(changeMapper.selectByIdForUpdate(301L)).thenReturn(secondRestore);
        assertThrows(ServiceException.class, () -> service.applyChange(301L, 99L));
    }

    @Test
    void applyOtherStatesValidation()
    {
        ScmSupplierBankChange change = change(300L, 10L, 20L, "SUSPEND", "APPROVED", null);
        when(changeMapper.selectByIdForUpdate(300L)).thenReturn(change);
        ScmSupplierBankAccount suspended = account(20L, 10L, "SUSPENDED", 0);
        when(accountMapper.selectById(20L)).thenReturn(suspended);
        when(controlMapper.selectForUpdate(10L, "USD", "PURCHASE_PAYMENT")).thenReturn(control(900L, 10L, null, 1));
        when(accountMapper.selectByIdForUpdate(20L)).thenReturn(suspended);
        assertThrows(ServiceException.class, () -> service.applyChange(300L, 99L));

        ScmSupplierBankChange setPrimary = change(301L, 10L, 20L, "SET_PRIMARY", "APPROVED", null);
        when(changeMapper.selectByIdForUpdate(301L)).thenReturn(setPrimary);
        ScmSupplierBankAccount active = account(20L, 10L, "ACTIVE", 0);
        when(accountMapper.selectById(20L)).thenReturn(active);
        ScmSupplierBankControl control901 = control(901L, 10L, null, 1);
        when(controlMapper.selectForUpdate(10L, "USD", "PURCHASE_PAYMENT")).thenReturn(control901);
        when(accountMapper.selectByIdForUpdate(20L)).thenReturn(active);
        service.applyChange(301L, 99L);
        assertEquals(1, active.getIsPrimary());
        assertEquals(20L, control901.getPrimaryAccountId());
        assertEquals(2, control901.getVersion());
    }

    @Test
    void queriesValidateFiltersHideSensitiveFieldsAndCheckExistence()
    {
        ScmSupplierBankAccount account = account(20L, 10L, "ACTIVE", 1);
        account.setCurrentVersionId(501L);
        ScmSupplierBankAccountVersion current = version(501L, 20L, 1, "ACTIVE");
        current.setAccountNoMasked("****1234");
        current.setVerificationStatus("VERIFIED");
        when(accountMapper.selectById(20L)).thenReturn(account);
        when(versionMapper.selectById(501L)).thenReturn(current);
        when(versionMapper.selectByBankAccountId(20L)).thenReturn(List.of(current));

        AccountVO detail = service.accountDetail(20L);
        assertEquals("****1234", detail.accountNoMasked());
        assertEquals("VERIFIED", detail.verificationStatus());
        assertFalse(detail.toString().contains(ACCOUNT_NO));
        assertEquals("****1234", service.listVersions(20L).get(0).accountNoMasked());

        when(changeMapper.selectById(300L)).thenReturn(change(300L, 10L, 20L, "MODIFY", "APPROVED", 800L));
        ScmSupplierBankAccountVersion proposed = version(800L, 20L, 2, "APPROVED");
        proposed.setAccountNoMasked("****9999");
        when(versionMapper.selectById(800L)).thenReturn(proposed);
        ChangeVO changeVO = service.changeDetail(300L);
        assertEquals("****9999", changeVO.proposedVersion().accountNoMasked());
        assertFalse(changeVO.toString().contains(ACCOUNT_NO_2));

        ScmSupplierBankChangeReview review = new ScmSupplierBankChangeReview();
        review.setId(1L);
        review.setBankChangeId(300L);
        review.setReviewerId(88L);
        review.setReviewResult("APPROVED");
        review.setReviewedAt(LocalDateTime.now());
        review.setCreatedAt(LocalDateTime.now());
        when(changeMapper.selectById(300L)).thenReturn(change(300L, 10L, 20L, "MODIFY", "APPROVED", 800L));
        when(reviewMapper.selectByChangeId(300L)).thenReturn(List.of(review));
        List<ReviewVO> reviews = service.listReviews(300L);
        assertEquals(1, reviews.size());
        assertEquals("APPROVED", reviews.get(0).reviewResult());

        ServiceException accountMissing = assertThrows(ServiceException.class, () -> service.accountDetail(404L));
        assertEquals(404, accountMissing.getCode());
        ServiceException changeMissing = assertThrows(ServiceException.class, () -> service.changeDetail(404L));
        assertEquals(404, changeMissing.getCode());

        ScmSupplierBankDtos.AccountQuery badAccountQuery = new ScmSupplierBankDtos.AccountQuery();
        badAccountQuery.setAccountStatus("UNKNOWN");
        assertThrows(ServiceException.class,
                () -> service.pageAccounts(new Page<>(1, 10), badAccountQuery));
        ScmSupplierBankDtos.ChangeQuery badChangeQuery = new ScmSupplierBankDtos.ChangeQuery();
        badChangeQuery.setChangeType("UNKNOWN");
        assertThrows(ServiceException.class,
                () -> service.pageChanges(new Page<>(1, 10), badChangeQuery));

        Page<ScmSupplierBankAccount> resultPage = new Page<>(1, 10);
        resultPage.setRecords(List.of(account));
        resultPage.setTotal(1);
        when(accountMapper.selectPage(any(), any())).thenReturn(resultPage);
        IPage<AccountVO> page = service.pageAccounts(new Page<>(1, 10), new ScmSupplierBankDtos.AccountQuery());
        assertEquals(1, page.getRecords().size());
        assertEquals("****1234", page.getRecords().get(0).accountNoMasked());
    }

    private static ScmSupplier supplier(Long id)
    {
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(id);
        supplier.setSupplierCode("SCM-SP-202612-000001");
        return supplier;
    }

    private static ScmSupplierBankAccount account(Long id, Long supplierId, String status, int primary)
    {
        ScmSupplierBankAccount account = new ScmSupplierBankAccount();
        account.setId(id);
        account.setSupplierId(supplierId);
        account.setAccountCode("SCM-BA-202612-" + id);
        account.setAccountName("户名");
        account.setAccountType("CORPORATE");
        account.setAccountUsage("PURCHASE_PAYMENT");
        account.setCurrencyCode("USD");
        account.setBankName("开户行");
        account.setBankBranchName("支行");
        account.setBankCountryCode("US");
        account.setAccountStatus(status);
        account.setIsPrimary(primary);
        account.setVersion(1);
        account.setCreatedAt(LocalDateTime.of(2026, 12, 23, 9, 0));
        account.setUpdatedAt(LocalDateTime.of(2026, 12, 23, 9, 0));
        return account;
    }

    private static ScmSupplierBankAccountVersion version(Long id, Long accountId, int versionNo, String status)
    {
        ScmSupplierBankAccountVersion version = new ScmSupplierBankAccountVersion();
        version.setId(id);
        version.setBankAccountId(accountId);
        version.setVersionNo(versionNo);
        version.setAccountName("户名");
        version.setAccountNoEncrypted("enc");
        version.setAccountNoMasked("****1234");
        version.setAccountNoHmac(cipherHmac("6222020200001234"));
        version.setBankName("开户行");
        version.setBankBranchName("支行");
        version.setCurrencyCode("USD");
        version.setAccountUsage("PURCHASE_PAYMENT");
        version.setVersionStatus(status);
        version.setVerificationStatus("UNVERIFIED");
        version.setKeyVersion("V1");
        version.setCreatedAt(LocalDateTime.of(2026, 12, 23, 9, 0));
        return version;
    }

    private static String cipherHmac(String accountNo)
    {
        return new SupplierBankAccountCipher(KEY).hmac(accountNo);
    }

    private static ScmSupplierBankChange change(Long id, Long supplierId, Long bankAccountId, String type,
            String status, Long proposedVersionId)
    {
        ScmSupplierBankChange change = new ScmSupplierBankChange();
        change.setId(id);
        change.setChangeCode("SCM-BNK-202612-" + id);
        change.setSupplierId(supplierId);
        change.setBankAccountId(bankAccountId);
        change.setChangeType(type);
        change.setChangeStatus(status);
        change.setApplicantId(99L);
        change.setChangeReason("变更原因");
        change.setProposedAccountVersionId(proposedVersionId);
        change.setCreatedAt(LocalDateTime.of(2026, 12, 23, 9, 0));
        return change;
    }

    private static ScmSupplierBankControl control(Long id, Long supplierId, Long primaryAccountId, int version)
    {
        ScmSupplierBankControl control = new ScmSupplierBankControl();
        control.setId(id);
        control.setSupplierId(supplierId);
        control.setCurrencyCode("USD");
        control.setAccountUsage("PURCHASE_PAYMENT");
        control.setPrimaryAccountId(primaryAccountId);
        control.setVersion(version);
        control.setUpdatedAt(LocalDateTime.of(2026, 12, 23, 9, 0));
        return control;
    }

    private static ScmSupplierBankDtos.ChangeSaveRequest addRequest(Long supplierId, String accountNo)
    {
        return request(supplierId, null, "ADD", "新增供应商收款账户",
                new ScmSupplierBankDtos.AccountPayload("新户名", accountNo, "CORPORATE",
                        "PURCHASE_PAYMENT", "USD", "开户行", "支行", "US"));
    }

    private static ScmSupplierBankDtos.ChangeSaveRequest modifyRequest(Long supplierId, Long accountId,
            String accountNo)
    {
        return request(supplierId, accountId, "MODIFY", "修改收款账户",
                new ScmSupplierBankDtos.AccountPayload("新户名", accountNo, "CORPORATE",
                        "PURCHASE_PAYMENT", "USD", "开户行", "支行", "US"));
    }

    private static ScmSupplierBankDtos.ChangeSaveRequest actionRequest(Long supplierId, Long accountId,
            String type, String reason)
    {
        return request(supplierId, accountId, type, reason, null);
    }

    private static ScmSupplierBankDtos.ChangeSaveRequest request(Long supplierId, Long accountId, String type,
            String reason, ScmSupplierBankDtos.AccountPayload account)
    {
        return new ScmSupplierBankDtos.ChangeSaveRequest(supplierId, accountId, type, reason, account);
    }
}
