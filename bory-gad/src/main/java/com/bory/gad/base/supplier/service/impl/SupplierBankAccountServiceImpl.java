package com.bory.gad.base.supplier.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.security.BankAccountCipher;
import com.bory.gad.base.supplier.constants.SupplierConstants;
import com.bory.gad.base.supplier.domain.Supplier;
import com.bory.gad.base.supplier.domain.SupplierBankAccount;
import com.bory.gad.base.supplier.dto.SupplierBankAccountUpsertRequest;
import com.bory.gad.base.supplier.mapper.GadSupplierBankAccountMapper;
import com.bory.gad.base.supplier.mapper.GadSupplierMapper;
import com.bory.gad.base.supplier.mapper.SupplierReferenceQueryMapper;
import com.bory.gad.base.supplier.service.ISupplierBankAccountService;
import com.bory.gad.base.supplier.vo.SupplierBankAccountVO;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** GAD 供应商银行账户服务（AES-256-GCM 加密存储、仅返回末四位、唯一默认与账号去重）。 */
@Service("gadSupplierBankAccountServiceImpl")
public class SupplierBankAccountServiceImpl implements ISupplierBankAccountService {

    private static final String BIZ = SupplierConstants.BIZ_BANK_ACCOUNT;

    private static final String LABEL = "供应商银行账户";

    private final GadSupplierMapper supplierMapper;

    private final GadSupplierBankAccountMapper bankAccountMapper;

    private final SupplierReferenceQueryMapper referenceMapper;

    private final BankAccountCipher bankAccountCipher;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public SupplierBankAccountServiceImpl(GadSupplierMapper supplierMapper, GadSupplierBankAccountMapper bankAccountMapper,
                                          SupplierReferenceQueryMapper referenceMapper,
                                          BankAccountCipher bankAccountCipher, AuditTrail auditTrail,
                                          IdempotencyGuard idempotencyGuard) {
        this.supplierMapper = supplierMapper;
        this.bankAccountMapper = bankAccountMapper;
        this.referenceMapper = referenceMapper;
        this.bankAccountCipher = bankAccountCipher;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Override
    public List<SupplierBankAccountVO> list(Long supplierId) {
        Supplier supplier = requireSupplier(supplierId);
        List<SupplierBankAccount> accounts = bankAccountMapper.selectList(Wrappers.<SupplierBankAccount>lambdaQuery()
                .eq(SupplierBankAccount::getSupplierId, supplier.getId())
                .orderByDesc(SupplierBankAccount::getIsDefault)
                .orderByAsc(SupplierBankAccount::getCreatedAt)
                .orderByAsc(SupplierBankAccount::getId));
        return accounts.stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(Long supplierId, SupplierBankAccountUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        Long sid = ValueFormats.requireId(supplierId, "供应商ID");
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(SupplierConstants.ACTION_CREATE, sid, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireSupplier(sid);
        SupplierBankAccount account = new SupplierBankAccount();
        String status = normalizeStatus(request.getAccountStatus(), SupplierConstants.STATUS_ACTIVE);
        Integer isDefault = normalizeFlag(request.getIsDefault(), 0, "是否默认账户");
        if (isDefault == 1 && !SupplierConstants.STATUS_ACTIVE.equals(status)) {
            throw new ServiceException("停用的银行账户不能设为默认账户");
        }
        fillBasicFields(account, request, status, isDefault, SupplierConstants.DEFAULT_CURRENCY, null);
        String normalized = bankAccountCipher.normalize(request.getBankAccountNo());
        if (!StringUtils.hasText(normalized)) {
            throw new ServiceException("银行账号不能为空");
        }
        if (normalized.length() > SupplierConstants.BANK_ACCOUNT_MAX_LENGTH) {
            throw new ServiceException("银行账号超长，最多 " + SupplierConstants.BANK_ACCOUNT_MAX_LENGTH + " 位");
        }
        String hash = bankAccountCipher.hash(normalized);
        ensureAccountUnique(sid, hash, null);
        byte[] ciphertext = bankAccountCipher.encrypt(normalized);
        LocalDateTime now = LocalDateTime.now();
        account.setSupplierId(sid);
        account.setBankAccountCiphertext(ciphertext);
        account.setBankAccountHash(hash);
        account.setBankAccountLast4(bankAccountCipher.last4(normalized));
        account.setDelFlag("0");
        account.setCreatedBy(operator.getOperatorId());
        account.setUpdatedBy(operator.getOperatorId());
        account.setCreatedAt(now);
        account.setUpdatedAt(now);
        if (isDefault == 1) {
            clearDefault(sid, null, operator, now);
        }
        try {
            bankAccountMapper.insert(account);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("该供应商已存在相同银行账号或已启用默认账户，请重试");
        }
        auditTrail.logStatus(BIZ, account.getId(), StatusLog.DIM_BUSINESS,
                null, status, SupplierConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, account.getId(), operator.getOperatorId());
        return String.valueOf(account.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long supplierId, Long accountId, SupplierBankAccountUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        Long sid = ValueFormats.requireId(supplierId, "供应商ID");
        Long aid = ValueFormats.requireId(accountId, "银行账户ID");
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(SupplierConstants.ACTION_UPDATE, sid, aid, request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        requireSupplier(sid);
        SupplierBankAccount current = requireAccount(sid, aid);
        String status = normalizeStatus(request.getAccountStatus(), current.getAccountStatus());
        Integer isDefault = normalizeFlag(request.getIsDefault(), current.getIsDefault(), "是否默认账户");
        if (isDefault == 1 && !SupplierConstants.STATUS_ACTIVE.equals(status)) {
            throw new ServiceException("停用的银行账户不能设为默认账户");
        }
        SupplierBankAccount patch = new SupplierBankAccount();
        fillBasicFields(patch, request, status, isDefault, current.getCurrency(), current);
        LocalDateTime now = LocalDateTime.now();
        if (isDefault == 1) {
            clearDefault(sid, aid, operator, now);
        }
        String normalized = bankAccountCipher.normalize(request.getBankAccountNo());
        boolean changeAccountNo = StringUtils.hasText(normalized);
        byte[] ciphertext = null;
        String hash = null;
        String last4 = null;
        if (changeAccountNo) {
            if (normalized.length() > SupplierConstants.BANK_ACCOUNT_MAX_LENGTH) {
                throw new ServiceException("银行账号超长，最多 " + SupplierConstants.BANK_ACCOUNT_MAX_LENGTH + " 位");
            }
            hash = bankAccountCipher.hash(normalized);
            ensureAccountUnique(sid, hash, aid);
            ciphertext = bankAccountCipher.encrypt(normalized);
            last4 = bankAccountCipher.last4(normalized);
        }
        var wrapper = Wrappers.<SupplierBankAccount>lambdaUpdate()
                .set(SupplierBankAccount::getAccountName, patch.getAccountName())
                .set(SupplierBankAccount::getBankName, patch.getBankName())
                .set(SupplierBankAccount::getBankBranch, patch.getBankBranch())
                .set(SupplierBankAccount::getBankCode, patch.getBankCode())
                .set(SupplierBankAccount::getCurrency, patch.getCurrency())
                .set(SupplierBankAccount::getIsDefault, patch.getIsDefault())
                .set(SupplierBankAccount::getAccountStatus, patch.getAccountStatus())
                .set(SupplierBankAccount::getRemark, patch.getRemark())
                .set(SupplierBankAccount::getUpdatedBy, operator.getOperatorId())
                .set(SupplierBankAccount::getUpdatedAt, now)
                .eq(SupplierBankAccount::getId, aid)
                .eq(SupplierBankAccount::getSupplierId, sid);
        if (changeAccountNo) {
            wrapper.set(SupplierBankAccount::getBankAccountCiphertext, ciphertext)
                    .set(SupplierBankAccount::getBankAccountLast4, last4)
                    .set(SupplierBankAccount::getBankAccountHash, hash);
        }
        int rows;
        try {
            rows = bankAccountMapper.update(null, wrapper);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("该供应商已存在相同银行账号或已启用默认账户，请重试");
        }
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(BIZ, aid, StatusLog.DIM_BUSINESS,
                current.getAccountStatus(), status, SupplierConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, aid, operator.getOperatorId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long supplierId, Long accountId, String rawKey) {
        Long sid = ValueFormats.requireId(supplierId, "供应商ID");
        Long aid = ValueFormats.requireId(accountId, "银行账户ID");
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, SupplierConstants.ACTION_DELETE,
                str(sid), str(aid)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        requireSupplier(sid);
        SupplierBankAccount current = requireAccount(sid, aid);
        int rows = bankAccountMapper.update(null, Wrappers.<SupplierBankAccount>lambdaUpdate()
                .set(SupplierBankAccount::getDelFlag, "2")
                .set(SupplierBankAccount::getUpdatedBy, operator.getOperatorId())
                .set(SupplierBankAccount::getUpdatedAt, LocalDateTime.now())
                .eq(SupplierBankAccount::getId, aid)
                .eq(SupplierBankAccount::getSupplierId, sid));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(BIZ, aid, StatusLog.DIM_BUSINESS,
                current.getAccountStatus(), SupplierConstants.STATUS_DELETED,
                SupplierConstants.ACTION_DELETE, operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, aid, operator.getOperatorId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeDefault(Long supplierId, Long accountId, String rawKey) {
        Long sid = ValueFormats.requireId(supplierId, "供应商ID");
        Long aid = ValueFormats.requireId(accountId, "银行账户ID");
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, SupplierConstants.ACTION_SET_DEFAULT,
                str(sid), str(aid)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        requireSupplier(sid);
        SupplierBankAccount current = requireAccount(sid, aid);
        if (!SupplierConstants.STATUS_ACTIVE.equals(current.getAccountStatus())) {
            throw new ServiceException("停用的银行账户不能设为默认账户");
        }
        if (Integer.valueOf(1).equals(current.getIsDefault())) {
            throw new ServiceException("该银行账户已是默认账户");
        }
        LocalDateTime now = LocalDateTime.now();
        clearDefault(sid, aid, operator, now);
        int rows = bankAccountMapper.update(null, Wrappers.<SupplierBankAccount>lambdaUpdate()
                .set(SupplierBankAccount::getIsDefault, 1)
                .set(SupplierBankAccount::getUpdatedBy, operator.getOperatorId())
                .set(SupplierBankAccount::getUpdatedAt, now)
                .eq(SupplierBankAccount::getId, aid)
                .eq(SupplierBankAccount::getSupplierId, sid));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(BIZ, aid, StatusLog.DIM_BUSINESS,
                current.getAccountStatus(), current.getAccountStatus(),
                SupplierConstants.ACTION_SET_DEFAULT, operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, aid, operator.getOperatorId());
    }

    private void fillBasicFields(SupplierBankAccount target, SupplierBankAccountUpsertRequest request,
                                 String status, Integer isDefault, String fallbackCurrency,
                                 SupplierBankAccount current) {
        target.setAccountName(ValueFormats.requireText(request.getAccountName(), "账户名称", 200));
        target.setBankName(ValueFormats.requireText(request.getBankName(), "开户银行", 150));
        target.setBankBranch(ValueFormats.trimToNull(request.getBankBranch(), 150, "开户支行"));
        target.setBankCode(ValueFormats.trimToNull(request.getBankCode(), 20, "银行联行号"));
        String currency = StringUtils.hasText(request.getCurrency())
                ? request.getCurrency().trim().toUpperCase()
                : (current == null ? fallbackCurrency : current.getCurrency());
        if (!StringUtils.hasText(currency)) {
            currency = SupplierConstants.DEFAULT_CURRENCY;
        }
        if (currency.length() > 3) {
            throw new ServiceException("币种超长，最多 3 字符");
        }
        if (referenceMapper.countEnabledCurrency(currency) <= 0) {
            throw new ServiceException("币种不存在或已停用：" + currency);
        }
        target.setCurrency(currency);
        target.setIsDefault(isDefault);
        target.setAccountStatus(status);
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 500, "备注"));
    }

    private void ensureAccountUnique(Long supplierId, String hash, Long excludeId) {
        var query = Wrappers.<SupplierBankAccount>lambdaQuery()
                .eq(SupplierBankAccount::getSupplierId, supplierId)
                .eq(SupplierBankAccount::getBankAccountHash, hash);
        if (excludeId != null) {
            query.ne(SupplierBankAccount::getId, excludeId);
        }
        if (bankAccountMapper.selectCount(query) > 0L) {
            throw new ServiceException("该供应商已存在相同银行账号");
        }
    }

    private void clearDefault(Long supplierId, Long excludeId, OperatorContext operator, LocalDateTime now) {
        var wrapper = Wrappers.<SupplierBankAccount>lambdaUpdate()
                .set(SupplierBankAccount::getIsDefault, 0)
                .set(SupplierBankAccount::getUpdatedBy, operator.getOperatorId())
                .set(SupplierBankAccount::getUpdatedAt, now)
                .eq(SupplierBankAccount::getSupplierId, supplierId)
                .eq(SupplierBankAccount::getIsDefault, 1);
        if (excludeId != null) {
            wrapper.ne(SupplierBankAccount::getId, excludeId);
        }
        bankAccountMapper.update(null, wrapper);
    }

    private Supplier requireSupplier(Long supplierId) {
        Long sid = ValueFormats.requireId(supplierId, "供应商ID");
        Supplier supplier = supplierMapper.selectOne(Wrappers.<Supplier>lambdaQuery()
                .eq(Supplier::getId, sid)
                .last("LIMIT 1"));
        if (supplier == null) {
            throw new ServiceException("供应商不存在或已删除");
        }
        return supplier;
    }

    private SupplierBankAccount requireAccount(Long supplierId, Long accountId) {
        Long aid = ValueFormats.requireId(accountId, "银行账户ID");
        SupplierBankAccount account = bankAccountMapper.selectOne(Wrappers.<SupplierBankAccount>lambdaQuery()
                .eq(SupplierBankAccount::getId, aid)
                .eq(SupplierBankAccount::getSupplierId, supplierId)
                .last("LIMIT 1"));
        if (account == null) {
            throw new ServiceException("银行账户不存在或不属于该供应商");
        }
        return account;
    }

    private static String normalizeStatus(String value, String fallback) {
        String status = StringUtils.hasText(value) ? value.trim().toUpperCase() : fallback;
        if (!SupplierConstants.STATUSES.contains(status)) {
            throw new ServiceException("不支持的账户状态：" + status);
        }
        return status;
    }

    private static Integer normalizeFlag(Integer value, Integer fallback, String fieldName) {
        Integer flag = value == null ? fallback : value;
        if (flag == null || (flag != 0 && flag != 1)) {
            throw new ServiceException(fieldName + "取值不正确");
        }
        return flag;
    }

    private SupplierBankAccountVO toVO(SupplierBankAccount account) {
        SupplierBankAccountVO vo = new SupplierBankAccountVO();
        vo.setId(ValueFormats.id(account.getId()));
        vo.setSupplierId(ValueFormats.id(account.getSupplierId()));
        vo.setAccountName(account.getAccountName());
        vo.setBankName(account.getBankName());
        vo.setBankBranch(account.getBankBranch());
        vo.setBankAccountLast4(account.getBankAccountLast4());
        vo.setBankAccountMasked(account.getBankAccountLast4() == null
                ? null : "**** **** " + account.getBankAccountLast4());
        vo.setBankCode(account.getBankCode());
        vo.setCurrency(account.getCurrency());
        vo.setIsDefault(account.getIsDefault());
        vo.setAccountStatus(account.getAccountStatus());
        vo.setRemark(account.getRemark());
        vo.setCreatedBy(ValueFormats.id(account.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(account.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(account.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(account.getUpdatedAt()));
        return vo;
    }

    private String upsertFingerprint(String action, Long supplierId, Long accountId,
                                     SupplierBankAccountUpsertRequest r) {
        String accountNo = bankAccountCipher.normalize(r.getBankAccountNo());
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(supplierId), str(accountId),
                trim(r.getAccountName()), trim(r.getBankName()), trim(r.getBankBranch()),
                accountNo == null ? "" : accountNo, trim(r.getBankCode()), trim(r.getCurrency()),
                str(r.getIsDefault()), trim(r.getAccountStatus()), trim(r.getRemark())));
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
