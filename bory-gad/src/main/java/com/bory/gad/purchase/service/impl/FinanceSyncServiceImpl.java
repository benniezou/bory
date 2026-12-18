package com.bory.gad.purchase.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.purchase.domain.FinanceSyncLog;
import com.bory.gad.purchase.domain.InvoiceRegister;
import com.bory.gad.purchase.domain.PurchaseLedgerView;
import com.bory.gad.purchase.mapper.FinanceSyncLogMapper;
import com.bory.gad.purchase.mapper.InvoiceRegisterMapper;
import com.bory.gad.purchase.mapper.PurchaseLedgerMapper;
import com.bory.gad.purchase.mapper.SupplyUserMapper;
import com.bory.gad.purchase.service.FinanceSyncService;
import com.bory.gad.purchase.support.LedgerRules;
import com.bory.gad.purchase.vo.FinanceSyncLogVO;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 财务同步实现（GAD-02.1.8 §8 / D04，AC8-E02）。
 *
 * <p>本模块是 GAD 内部留痕：一次同步只追加一条 {@code gad_finance_sync_log}
 * 并汇总期间内 GAD 侧可见的行数，<b>不真正调用 FMS、不生成凭证</b>（AC8-E06 / PR-ACCNT-012）。
 * 付款/应付数据财务尚未回传时状态记 MISSING、字段进 missing_fields，对应金额列保持 null——缺失 ≠ 0。
 * 同步不改业务状态；单票推送成功才回写发票的 sync_batch_no（CAS）。
 */
@Service
public class FinanceSyncServiceImpl implements FinanceSyncService {

    private static final Logger log = LoggerFactory.getLogger(FinanceSyncServiceImpl.class);

    private static final String BIZ = LedgerRules.BIZ_FINANCE_SYNC;

    private static final String LABEL = "财务同步日志";

    private static final int HISTORY_DEFAULT_LIMIT = 20;

    private static final int HISTORY_MAX_LIMIT = 100;

    private static final ObjectMapper JSON = new ObjectMapper();

    /** 目标系统恒为 FMS（表默认值），GAD 不对接其它财务系统。 */
    private static final List<String> SYNC_TYPES = Arrays.asList(
            LedgerRules.SYNC_TYPE_INVOICE, LedgerRules.SYNC_TYPE_PAYMENT,
            LedgerRules.SYNC_TYPE_PAYABLE, LedgerRules.SYNC_TYPE_LEDGER);

    private final FinanceSyncLogMapper syncLogMapper;

    private final InvoiceRegisterMapper invoiceMapper;

    private final PurchaseLedgerMapper ledgerMapper;

    private final SupplyUserMapper userMapper;

    private final CompanyScopeResolver companyScopeResolver;

    private final IdempotencyGuard idempotencyGuard;

    private final AuditTrail auditTrail;

    private final BusinessNumberGenerator numberGenerator;

    public FinanceSyncServiceImpl(FinanceSyncLogMapper syncLogMapper, InvoiceRegisterMapper invoiceMapper,
                                  PurchaseLedgerMapper ledgerMapper, SupplyUserMapper userMapper,
                                  CompanyScopeResolver companyScopeResolver,
                                  IdempotencyGuard idempotencyGuard, AuditTrail auditTrail,
                                  BusinessNumberGenerator numberGenerator) {
        this.syncLogMapper = syncLogMapper;
        this.invoiceMapper = invoiceMapper;
        this.ledgerMapper = ledgerMapper;
        this.userMapper = userMapper;
        this.companyScopeResolver = companyScopeResolver;
        this.idempotencyGuard = idempotencyGuard;
        this.auditTrail = auditTrail;
        this.numberGenerator = numberGenerator;
    }
    // ------------------------------------------------------------ 手动触发同步

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FinanceSyncLogVO sync(Long companyId, String syncType, String periodKey, String remark,
                                 String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String type = requireSyncType(syncType);
        String period = LedgerRules.requirePeriodKey(StringUtils.hasText(periodKey)
                ? periodKey.trim() : currentPeriod());
        String note = ValueFormats.trimToNull(remark, 500, "备注");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "SYNC", str(companyId),
                type, period, note));
        Long replayedId = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayedId != null) {
            return toVO(requireLogInCompany(companyId, replayedId), true);
        }
        SyncOutcome outcome = evaluate(companyId, type, period);
        FinanceSyncLog log = newLog(companyId, type, period, fingerprint, operator, note);
        log.setRowCount(outcome.rowCount);
        log.setStatus(outcome.status);
        log.setErrorMessage(outcome.errorMessage);
        log.setMissingFields(outcome.missingFields == null || outcome.missingFields.isEmpty()
                ? null : toJsonArray(outcome.missingFields));
        insertLog(log);
        auditTrail.logStatus(companyId, LedgerRules.LOG_SYNC, log.getId(), StatusLog.DIM_BUSINESS,
                null, outcome.status, LedgerRules.ACTION_SYNC, operator,
                "手动同步 " + type + " 期间 " + period);
        idempotencyGuard.record(BIZ, key, fingerprint, log.getId(), companyId, operator.getOperatorId());
        return toVO(log, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FinanceSyncLogVO syncInvoice(Long companyId, Long invoiceId, String remark, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (invoiceId == null) {
            throw new ServiceException("缺少发票ID");
        }
        InvoiceRegister invoice = invoiceMapper.selectOne(Wrappers.<InvoiceRegister>lambdaQuery()
                .eq(InvoiceRegister::getId, invoiceId)
                .eq(InvoiceRegister::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (invoice == null) {
            throw new ServiceException("发票登记不存在或无权访问");
        }
        String note = ValueFormats.trimToNull(remark, 500, "备注");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "SYNC_INVOICE", str(companyId),
                str(invoiceId), str(invoice.getVersionNo()), note));
        Long replayedId = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayedId != null) {
            return toVO(requireLogInCompany(companyId, replayedId), true);
        }
        String period = invoice.getInvoiceDate() == null ? currentPeriod()
                : String.format("%04d%02d", invoice.getInvoiceDate().getYear(),
                        invoice.getInvoiceDate().getMonthValue());
        String batchNo = nextBatchNo();
        FinanceSyncLog log = newLog(companyId, LedgerRules.SYNC_TYPE_INVOICE, period, fingerprint,
                operator, note);
        log.setSyncBatchNo(batchNo);
        log.setRowCount(1);
        log.setStatus(LedgerRules.SYNC_SUCCESS);
        log.setRequestPayload(payload(LedgerRules.SYNC_TYPE_INVOICE, period, batchNo,
                "invoiceNo=" + invoice.getInvoiceNo()));
        insertLog(log);
        // 同步成功才回写批次号；发票登记本身不因同步失败改变（接口冻结口径）。
        // 裸 set 更新带 company_id + version_no 谓词，SQL 层杜绝跨租户改写。
        int rows = invoiceMapper.update(null, Wrappers.<InvoiceRegister>lambdaUpdate()
                .eq(InvoiceRegister::getId, invoice.getId())
                .eq(InvoiceRegister::getCompanyId, companyId)
                .eq(InvoiceRegister::getVersionNo, invoice.getVersionNo())
                .set(InvoiceRegister::getSyncBatchNo, batchNo)
                .set(InvoiceRegister::getVersionNo, ValueFormats.nextVersion(invoice.getVersionNo()))
                .set(InvoiceRegister::getUpdatedBy, operator.getOperatorId())
                .set(InvoiceRegister::getUpdatedAt, LocalDateTime.now()));
        OptimisticLockUtils.checkUpdated(rows, "发票登记");
        auditTrail.logStatus(companyId, LedgerRules.LOG_SYNC, log.getId(), StatusLog.DIM_BUSINESS,
                null, LedgerRules.SYNC_SUCCESS, LedgerRules.ACTION_SYNC, operator,
                "单票推送 发票ID " + invoiceId + "，批次 " + batchNo);
        idempotencyGuard.record(BIZ, key, fingerprint, log.getId(), companyId, operator.getOperatorId());
        return toVO(log, false);
    }

    // ------------------------------------------------------------ 只读历史

    @Override
    public List<FinanceSyncLogVO> history(Long companyId, Integer limit) {
        assertReadable(companyId);
        int size = limit == null || limit <= 0 ? HISTORY_DEFAULT_LIMIT
                : Math.min(limit, HISTORY_MAX_LIMIT);
        List<FinanceSyncLog> rows = syncLogMapper.selectRecent(companyId, size);
        List<FinanceSyncLogVO> result = new ArrayList<>();
        for (FinanceSyncLog row : rows) {
            result.add(toVO(row, false));
        }
        fillSyncedNames(result);
        return result;
    }

    @Override
    public FinanceSyncLogVO latest(Long companyId, String syncType, String periodKey) {
        assertReadable(companyId);
        String type = requireSyncType(syncType);
        String period = StringUtils.hasText(periodKey)
                ? LedgerRules.requirePeriodKey(periodKey.trim()) : null;
        FinanceSyncLog log = syncLogMapper.selectLatestByPeriod(companyId, type, period);
        if (log == null) {
            return null;
        }
        FinanceSyncLogVO vo = toVO(log, false);
        fillSyncedNames(java.util.Collections.singletonList(vo));
        return vo;
    }
    // ------------------------------------------------------------ 内部：同步口径计算

    /** 同步结果：只汇总 GAD 侧可见数据；财务专属数据（付款/应付）未回传即 MISSING，绝不写 0。 */
    private SyncOutcome evaluate(Long companyId, String type, String period) {
        SyncOutcome outcome = new SyncOutcome();
        LocalDate monthStart = LocalDate.of(Integer.parseInt(period.substring(0, 4)),
                Integer.parseInt(period.substring(4)), 1);
        LocalDate monthEnd = monthStart.plusMonths(1).minusDays(1);
        if (LedgerRules.SYNC_TYPE_INVOICE.equals(type)) {
            outcome.rowCount = (int) (long) invoiceMapper.selectCount(Wrappers.<InvoiceRegister>lambdaQuery()
                    .eq(InvoiceRegister::getCompanyId, companyId)
                    .ge(InvoiceRegister::getInvoiceDate, monthStart)
                    .le(InvoiceRegister::getInvoiceDate, monthEnd));
            if (outcome.rowCount > 0) {
                outcome.status = LedgerRules.SYNC_SUCCESS;
            } else {
                outcome.status = LedgerRules.SYNC_MISSING;
                outcome.missingFields = Arrays.asList("invoiceRegister");
                outcome.errorMessage = "该期间 GAD 侧无发票登记：发票列按缺失处理（缺失≠0），"
                        + "待财务回传或补登后重新同步";
            }
            return outcome;
        }
        if (LedgerRules.SYNC_TYPE_LEDGER.equals(type)) {
            outcome.rowCount = (int) (long) ledgerMapper.selectCount(Wrappers.<PurchaseLedgerView>lambdaQuery()
                    .eq(PurchaseLedgerView::getCompanyId, companyId)
                    .eq(PurchaseLedgerView::getPeriodKey, period));
            outcome.status = outcome.rowCount > 0 ? LedgerRules.SYNC_SUCCESS : LedgerRules.SYNC_MISSING;
            if (outcome.rowCount == 0) {
                outcome.missingFields = Arrays.asList("ledgerRows");
                outcome.errorMessage = "该期间无已确认执行记录，台账同步行数为 0（口径为缺失，不代表漏登已补齐）";
            }
            return outcome;
        }
        // PAYABLE / PAYMENT：GAD 不生成凭证、不代财务确认（AC8-E06 / PR-ACCNT-012），
        // 财务回传通道未接通前一律 MISSING，台账付款列保持 null（AC8-E02）
        outcome.rowCount = 0;
        outcome.status = LedgerRules.SYNC_MISSING;
        if (LedgerRules.SYNC_TYPE_PAYABLE.equals(type)) {
            outcome.missingFields = Arrays.asList("payableBalance");
            outcome.errorMessage = "财务应付数据尚未由财务模块回传：应付口径以财务为准，GAD 不自行推算";
        } else {
            outcome.missingFields = Arrays.asList("paidAmount", "paymentDate");
            outcome.errorMessage = "财务付款数据尚未由财务模块回传：台账付款列保持缺失，不填 0、不估算（AC8-E02）";
        }
        return outcome;
    }

    private FinanceSyncLog newLog(Long companyId, String type, String period, String fingerprint,
                                  OperatorContext operator, String remark) {
        String batchNo = nextBatchNo();
        FinanceSyncLog log = new FinanceSyncLog();
        log.setCompanyId(companyId);
        log.setSyncBatchNo(batchNo);
        log.setTargetSystem(LedgerRules.SYNC_TARGET_FMS);
        log.setSyncType(type);
        log.setPeriodKey(period);
        log.setRequestPayload(payload(type, period, batchNo, fingerprint));
        log.setRowCount(0);
        log.setDataAsOf(LocalDateTime.now());
        log.setSyncedBy(operator.getOperatorId());
        log.setSyncedAt(LocalDateTime.now());
        log.setRemark(remark);
        return log;
    }

    private void insertLog(FinanceSyncLog log) {
        try {
            syncLogMapper.insert(log);
        } catch (DuplicateKeyException ex) {
            // uk_gad_finance_sync_batch(company_id, sync_batch_no, sync_type) 兜底并发同批
            throw new ServiceException("同步批次并发冲突，请稍后重试");
        }
    }

    /** 批次号走统一编码引擎（GAD-FS 号池，见 20261216_gad02_number_rule_finance_sync.sql）。 */
    private String nextBatchNo() {
        return numberGenerator.next(LedgerRules.NUMBER_FINANCE_SYNC, null);
    }

    private static String payload(String type, String period, String batchNo, String detail) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("syncType", type);
        payload.put("periodKey", period);
        payload.put("syncBatchNo", batchNo);
        payload.put("summary", detail);
        payload.put("mode", "INTERNAL_TRACE_ONLY");
        try {
            return JSON.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new ServiceException("同步请求摘要序列化失败");
        }
    }

    private static String requireSyncType(String syncType) {
        String type = syncType == null ? "" : syncType.trim().toUpperCase();
        if (!SYNC_TYPES.contains(type)) {
            throw new ServiceException("同步类型仅支持 INVOICE/PAYMENT/PAYABLE/LEDGER，当前值：" + syncType);
        }
        return type;
    }

    private static String currentPeriod() {
        LocalDate now = LocalDate.now();
        return String.format("%04d%02d", now.getYear(), now.getMonthValue());
    }

    private FinanceSyncLog requireLogInCompany(Long companyId, Long id) {
        FinanceSyncLog log = syncLogMapper.selectOne(Wrappers.<FinanceSyncLog>lambdaQuery()
                .eq(FinanceSyncLog::getId, id)
                .eq(FinanceSyncLog::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (log == null) {
            throw new ServiceException("幂等命中的同步记录不存在，请联系管理员核对幂等键");
        }
        return log;
    }

    /** 只读入口同样收窄：跨公司查同步历史直接拒（AC8-E11）。 */
    private void assertReadable(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        OperatorContext operator = OperatorContext.current();
        if (!companyScopeResolver.readScope(operator.getOperatorId()).contains(companyId)) {
            throw new ServiceException("无权访问该公司的财务同步记录");
        }
    }
    // ------------------------------------------------------------ 出参

    private FinanceSyncLogVO toVO(FinanceSyncLog log, boolean replayed) {
        FinanceSyncLogVO vo = new FinanceSyncLogVO();
        vo.setId(log.getId() == null ? null : String.valueOf(log.getId()));
        vo.setCompanyId(str(log.getCompanyId()));
        vo.setSyncBatchNo(log.getSyncBatchNo());
        vo.setTargetSystem(log.getTargetSystem());
        vo.setSyncType(log.getSyncType());
        vo.setPeriodKey(log.getPeriodKey());
        vo.setRowCount(log.getRowCount());
        vo.setStatus(log.getStatus());
        vo.setErrorMessage(log.getErrorMessage());
        vo.setMissingFields(parseMissing(log.getMissingFields()));
        vo.setDataAsOf(ValueFormats.dateTime(log.getDataAsOf()));
        vo.setSyncedBy(log.getSyncedBy() == null ? null : String.valueOf(log.getSyncedBy()));
        vo.setSyncedAt(ValueFormats.dateTime(log.getSyncedAt()));
        vo.setRemark(log.getRemark());
        vo.setReplayed(replayed);
        return vo;
    }

    private void fillSyncedNames(List<FinanceSyncLogVO> rows) {
        Set<Long> ids = new LinkedHashSet<>();
        for (FinanceSyncLogVO row : rows) {
            if (row.getSyncedBy() != null) {
                try {
                    ids.add(Long.valueOf(row.getSyncedBy()));
                } catch (NumberFormatException ignored) {
                    // 非数字 ID 不参与姓名解析
                }
            }
        }
        if (ids.isEmpty()) {
            return;
        }
        Map<Long, String> names = new HashMap<>();
        for (Map<String, Object> row : userMapper.selectDisplayNames(ids)) {
            Object userId = row.get("userId");
            if (userId == null) {
                continue;
            }
            Object nick = row.get("nickName");
            Object login = row.get("userName");
            names.put(Long.valueOf(userId.toString()),
                    nick == null ? (login == null ? null : login.toString()) : nick.toString());
        }
        for (FinanceSyncLogVO row : rows) {
            if (row.getSyncedBy() == null) {
                continue;
            }
            try {
                row.setSyncedByName(names.get(Long.valueOf(row.getSyncedBy())));
            } catch (NumberFormatException ignored) {
                row.setSyncedByName(null);
            }
        }
    }

    /** missing_fields 是 JSON 列：按数组解析，脏数据回落逗号串。 */
    private static List<String> parseMissing(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        try {
            List<String> parsed = JSON.readValue(raw, new TypeReference<List<String>>() {
            });
            List<String> result = new ArrayList<>();
            for (String item : parsed) {
                if (item != null && !item.trim().isEmpty()) {
                    result.add(item.trim());
                }
            }
            return result;
        } catch (Exception ex) {
            log.warn("财务同步缺失字段非合法 JSON，按逗号串兜底解析: rawLength={}", raw.length(), ex);
            List<String> result = new ArrayList<>();
            for (String part : raw.split(",")) {
                if (!part.trim().isEmpty()) {
                    result.add(part.trim());
                }
            }
            return result;
        }
    }

    private static String toJsonArray(List<String> values) {
        try {
            return JSON.writeValueAsString(values);
        } catch (Exception ex) {
            throw new ServiceException("缺失字段清单序列化失败");
        }
    }

    private static String str(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String str(Integer value) {
        return value == null ? null : String.valueOf(value);
    }

    /** 单次同步的落库结果（状态 + 行数 + 缺失口径）。 */
    private static final class SyncOutcome {

        private int rowCount;

        private String status;

        private String errorMessage;

        private List<String> missingFields;
    }
}
