package com.bory.gad.base.contract.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.base.contract.constants.ContractConstants;
import com.bory.gad.base.contract.domain.Contract;
import com.bory.gad.base.contract.domain.ContractVersion;
import com.bory.gad.base.contract.dto.ContractQuery;
import com.bory.gad.base.contract.dto.ContractUpsertRequest;
import com.bory.gad.base.contract.mapper.ContractMapper;
import com.bory.gad.base.contract.mapper.ContractVersionMapper;
import com.bory.gad.base.contract.service.IContractService;
import com.bory.gad.base.contract.vo.ContractVO;
import com.bory.gad.base.contract.vo.ContractVersionVO;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 行政合同档案编排（GAD-01.04）。
 *
 * <p>状态机：DRAFT → PENDING → ACTIVE / REJECTED；ACTIVE → TERMINATED / EXPIRED；ACTIVE/EXPIRED/TERMINATED → CLOSED。
 * 同一服务商同一合同类型在有效期间内不允许重叠；审核/驳回不得由制单人/提交人本人执行；终止不得由制单人本人执行。
 *
 * <p>已知缺口（待主会话登记）：
 * <ol>
 *   <li>提交时「附件至少 1 份」校验依赖公共文件关系表，当前未接入，暂不校验。</li>
 *   <li>到期自动标记 EXPIRED 需定时任务，本服务只提供到期查询（expiring）；合同状态 EXPIRED 由调用方/任务另行推进。</li>
 * </ol>
 */
@Service
public class GadContractServiceImpl implements IContractService {

    private static final String BIZ = ContractTxService.BIZ;

    private final ContractTxService txService;

    private final ContractMapper contractMapper;

    private final ContractVersionMapper versionMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    private final ObjectMapper objectMapper;

    public GadContractServiceImpl(ContractTxService txService, ContractMapper contractMapper,
                               ContractVersionMapper versionMapper, IdempotencyGuard idempotencyGuard,
                               CompanyScopeResolver companyScopeResolver,
                               BusinessNumberGenerator numberGenerator, ObjectMapper objectMapper) {
        this.txService = txService;
        this.contractMapper = contractMapper;
        this.versionMapper = versionMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ContractVO> page(ContractQuery query) {
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<Contract> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<Contract>lambdaQuery()
                .eq(Contract::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getStatus()), Contract::getStatus, trim(query.getStatus()))
                .eq(StringUtils.hasText(query.getContractType()), Contract::getContractType,
                        trim(query.getContractType()))
                .eq(query.getProviderId() != null, Contract::getProviderId, query.getProviderId())
                .orderByDesc(Contract::getCreatedAt)
                .orderByDesc(Contract::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(Contract::getContractName, kw).or()
                    .like(Contract::getContractCode, kw));
        }
        IPage<Contract> source = contractMapper.selectPage(page, wrapper);
        Page<ContractVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        OperatorContext operator = OperatorContext.current();
        result.setRecords(source.getRecords().stream()
                .map(contract -> toVO(contract, null, operator))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ContractVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        Contract contract = require(company, id);
        return toVO(contract, listVersions(id), OperatorContext.current());
    }

    @Override
    public List<ContractVersionVO> versions(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        require(company, id);
        return listVersions(id).stream().map(this::toVersionVO).collect(Collectors.toList());
    }

    @Override
    public List<ContractVO> expiring(Long companyId, Integer days) {
        Long company = requireCompany(companyId);
        int window = days == null || days <= 0 ? ContractConstants.DEFAULT_EXPIRING_DAYS : days;
        LocalDate today = LocalDate.now();
        List<Contract> contracts = contractMapper.selectList(Wrappers.<Contract>lambdaQuery()
                .eq(Contract::getCompanyId, company)
                .eq(Contract::getStatus, ContractConstants.STATUS_ACTIVE)
                .ge(Contract::getEndDate, today)
                .le(Contract::getEndDate, today.plusDays(window))
                .orderByAsc(Contract::getEndDate)
                .orderByAsc(Contract::getId));
        OperatorContext operator = OperatorContext.current();
        return contracts.stream().map(contract -> toVO(contract, null, operator))
                .collect(Collectors.toList());
    }

    // ------------------------------------------------------------ 写动作

    @Override
    public String create(ContractUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ContractConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        Contract contract = new Contract();
        applyHeader(contract, request, companyId);
        assertNoOverlap(companyId, contract.getProviderId(), contract.getContractType(),
                contract.getStartDate(), contract.getEndDate(), null);
        contract.setContractCode(numberGenerator.next(ContractConstants.NUMBER_BIZ, companyId));
        contract.setStatus(ContractConstants.STATUS_DRAFT);
        LocalDateTime now = LocalDateTime.now();
        ContractVersion version = new ContractVersion();
        version.setVersionNo(1);
        version.setChangeType(ContractConstants.CHANGE_CREATE);
        version.setBeforeSnapshot(null);
        version.setAfterSnapshot(snapshot(contract));
        version.setChangeReason("新建合同");
        version.setSubmitterId(operator.getOperatorId());
        version.setSubmittedAt(now);
        return String.valueOf(txService.create(contract, version, operator, key, fingerprint));
    }

    @Override
    public void update(ContractUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Contract current = require(companyId, request.getId());
        if (!ContractConstants.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿合同可修改，当前状态：" + current.getStatus());
        }
        String changeReason = ValueFormats.requireText(request.getChangeReason(), "变更原因", 1000);
        String fingerprint = fingerprint(ContractConstants.ACTION_EDIT, companyId, current.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Contract patch = new Contract();
        applyHeader(patch, request, companyId);
        patch.setId(current.getId());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        Contract updated = merge(current, patch);
        ContractVersion version = new ContractVersion();
        version.setVersionNo(nextVersionNo(current.getId()));
        version.setChangeType(ContractConstants.CHANGE_AMEND);
        version.setBeforeSnapshot(snapshot(current));
        version.setAfterSnapshot(snapshot(updated));
        version.setChangeReason(changeReason);
        version.setSubmitterId(operator.getOperatorId());
        version.setSubmittedAt(LocalDateTime.now());
        txService.update(companyId, patch, version, operator, key, fingerprint);
    }

    @Override
    public void submit(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Contract current = require(companyId, id);
        if (!ContractConstants.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿合同可提交，当前状态：" + current.getStatus());
        }
        String fingerprint = fingerprint(ContractConstants.ACTION_SUBMIT, companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (current.getContractAmount() == null
                || current.getContractAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("合同金额必须大于 0");
        }
        if (current.getStartDate() == null || current.getEndDate() == null
                || current.getStartDate().isAfter(current.getEndDate())) {
            throw new ServiceException("合同开始日期不能晚于结束日期");
        }
        assertNoOverlap(companyId, current.getProviderId(), current.getContractType(),
                current.getStartDate(), current.getEndDate(), current.getId());
        Contract patch = new Contract();
        patch.setContractCode(current.getContractCode());
        patch.setStatus(ContractConstants.STATUS_PENDING);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, ContractConstants.STATUS_DRAFT, patch,
                ContractConstants.ACTION_SUBMIT, null, null, null, null, operator, key, fingerprint);
    }

    @Override
    public void approve(Long companyIdRaw, Long id, String comment, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Contract current = require(companyId, id);
        if (!ContractConstants.STATUS_PENDING.equals(current.getStatus())) {
            throw new ServiceException("仅待审核合同可审核，当前状态：" + current.getStatus());
        }
        assertNotSelfReview(current, latestVersion(id), operator, "审核");
        String text = ValueFormats.trimToNull(comment, 500, "审核意见");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ContractConstants.ACTION_APPROVE,
                str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Contract patch = new Contract();
        patch.setContractCode(current.getContractCode());
        patch.setStatus(ContractConstants.STATUS_ACTIVE);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, ContractConstants.STATUS_PENDING, patch,
                ContractConstants.ACTION_APPROVE, null, ContractConstants.REVIEW_APPROVED, text, null,
                operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Contract current = require(companyId, id);
        if (!ContractConstants.STATUS_PENDING.equals(current.getStatus())) {
            throw new ServiceException("仅待审核合同可驳回，当前状态：" + current.getStatus());
        }
        assertNotSelfReview(current, latestVersion(id), operator, "驳回");
        String text = ValueFormats.requireText(reason, "驳回原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ContractConstants.ACTION_REJECT,
                str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Contract patch = new Contract();
        patch.setContractCode(current.getContractCode());
        patch.setStatus(ContractConstants.STATUS_REJECTED);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, ContractConstants.STATUS_PENDING, patch,
                ContractConstants.ACTION_REJECT, null, ContractConstants.REVIEW_REJECTED, text, null,
                operator, key, fingerprint);
    }

    @Override
    public void terminate(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Contract current = require(companyId, id);
        if (!ContractConstants.STATUS_ACTIVE.equals(current.getStatus())) {
            throw new ServiceException("仅生效合同可终止，当前状态：" + current.getStatus());
        }
        if (Objects.equals(current.getCreatedBy(), operator.getOperatorId())) {
            throw new ServiceException("终止操作人不能是合同制单人本人，请交由他人处理");
        }
        String text = ValueFormats.requireText(reason, "终止原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ContractConstants.ACTION_TERMINATE,
                str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        Contract patch = new Contract();
        patch.setContractCode(current.getContractCode());
        patch.setStatus(ContractConstants.STATUS_TERMINATED);
        patch.setTerminationReason(text);
        patch.setTerminatedAt(now);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        Contract after = merge(current, patch);
        after.setStatus(ContractConstants.STATUS_TERMINATED);
        after.setTerminationReason(text);
        after.setTerminatedAt(now);
        ContractVersion version = new ContractVersion();
        version.setVersionNo(nextVersionNo(id));
        version.setChangeType(ContractConstants.CHANGE_TERMINATE);
        version.setBeforeSnapshot(snapshot(current));
        version.setAfterSnapshot(snapshot(after));
        version.setChangeReason(text);
        version.setSubmitterId(operator.getOperatorId());
        version.setSubmittedAt(now);
        txService.transition(companyId, id, ContractConstants.STATUS_ACTIVE, patch,
                ContractConstants.ACTION_TERMINATE, null, null, text, version, operator, key, fingerprint);
    }

    @Override
    public void close(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Contract current = require(companyId, id);
        String status = current.getStatus();
        if (!ContractConstants.STATUS_ACTIVE.equals(status)
                && !ContractConstants.STATUS_EXPIRED.equals(status)
                && !ContractConstants.STATUS_TERMINATED.equals(status)) {
            throw new ServiceException("仅生效、已到期或已终止的合同可关闭，当前状态：" + status);
        }
        String text = ValueFormats.trimToNull(reason, 500, "关闭原因");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ContractConstants.ACTION_CLOSE,
                str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Contract patch = new Contract();
        patch.setContractCode(current.getContractCode());
        patch.setStatus(ContractConstants.STATUS_CLOSED);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, status, patch, ContractConstants.ACTION_CLOSE,
                null, null, text, null, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private void assertNotSelfReview(Contract current, ContractVersion latest, OperatorContext operator,
                                     String action) {
        Long operatorId = operator.getOperatorId();
        if (Objects.equals(current.getCreatedBy(), operatorId)
                || (latest != null && Objects.equals(latest.getSubmitterId(), operatorId))) {
            throw new ServiceException("不能由合同制单人/提交人本人" + action + "，请交由他人处理");
        }
    }

    private void applyHeader(Contract contract, ContractUpsertRequest request, Long companyId) {
        contract.setCompanyId(companyId);
        contract.setContractName(ValueFormats.requireText(request.getContractName(), "合同名称", 200));
        contract.setContractType(ValueFormats.requireText(request.getContractType(), "合同类型", 64));
        LocalDate startDate = request.getStartDate();
        LocalDate endDate = request.getEndDate();
        if (startDate == null || endDate == null) {
            throw new ServiceException("合同开始日期和结束日期不能为空");
        }
        if (startDate.isAfter(endDate)) {
            throw new ServiceException("合同开始日期不能晚于结束日期");
        }
        contract.setStartDate(startDate);
        contract.setEndDate(endDate);
        contract.setSignDate(request.getSignDate());
        if (request.getContractAmount() != null
                && request.getContractAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("合同金额必须大于 0");
        }
        contract.setContractAmount(request.getContractAmount());
        if (request.getTaxRate() != null && request.getTaxRate().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("税率不能为负数");
        }
        contract.setTaxRate(request.getTaxRate());
        contract.setProviderId(request.getProviderId());
        contract.setSupplierId(request.getSupplierId());
        contract.setCurrencyCode(ValueFormats.trimToNull(request.getCurrencyCode(), 8, "币种编码"));
        contract.setResponsibleDeptId(request.getResponsibleDeptId());
        contract.setResponsibleUserId(request.getResponsibleUserId());
        Integer renewalFlag = request.getRenewalFlag() == null ? Integer.valueOf(0) : request.getRenewalFlag();
        if (renewalFlag != 0 && renewalFlag != 1) {
            throw new ServiceException("是否允许续约只能为 0 或 1");
        }
        contract.setRenewalFlag(renewalFlag);
        if (request.getReminderDays() != null && request.getReminderDays() < 0) {
            throw new ServiceException("到期提前提醒天数不能为负数");
        }
        contract.setReminderDays(request.getReminderDays());
        contract.setContractSummary(ValueFormats.trimToNull(request.getContractSummary(), 2000, "合同摘要"));
        contract.setRemark(ValueFormats.trimToNull(request.getRemark(), 500, "备注"));
    }

    private void assertNoOverlap(Long companyId, Long providerId, String contractType,
                                 LocalDate startDate, LocalDate endDate, Long excludeId) {
        if (providerId == null) {
            return;
        }
        Long count = contractMapper.selectCount(Wrappers.<Contract>lambdaQuery()
                .eq(Contract::getCompanyId, companyId)
                .eq(Contract::getProviderId, providerId)
                .eq(Contract::getContractType, contractType)
                .in(Contract::getStatus, ContractConstants.OCCUPYING_STATUSES)
                .le(Contract::getStartDate, endDate)
                .ge(Contract::getEndDate, startDate)
                .ne(excludeId != null, Contract::getId, excludeId));
        if (count != null && count > 0L) {
            throw new ServiceException("同一服务商同一合同类型在所选期间内已存在有效合同");
        }
    }

    private Contract merge(Contract current, Contract patch) {
        Contract updated = new Contract();
        updated.setId(current.getId());
        updated.setCompanyId(current.getCompanyId());
        updated.setContractCode(current.getContractCode());
        updated.setContractName(patch.getContractName());
        updated.setContractType(patch.getContractType());
        updated.setProviderId(patch.getProviderId());
        updated.setSupplierId(patch.getSupplierId());
        updated.setSignDate(patch.getSignDate());
        updated.setStartDate(patch.getStartDate());
        updated.setEndDate(patch.getEndDate());
        updated.setCurrencyCode(patch.getCurrencyCode());
        updated.setContractAmount(patch.getContractAmount());
        updated.setTaxRate(patch.getTaxRate());
        updated.setResponsibleDeptId(patch.getResponsibleDeptId());
        updated.setResponsibleUserId(patch.getResponsibleUserId());
        updated.setRenewalFlag(patch.getRenewalFlag());
        updated.setReminderDays(patch.getReminderDays());
        updated.setContractSummary(patch.getContractSummary());
        updated.setRemark(patch.getRemark());
        updated.setStatus(patch.getStatus() != null ? patch.getStatus() : current.getStatus());
        updated.setTerminationReason(patch.getTerminationReason() != null
                ? patch.getTerminationReason() : current.getTerminationReason());
        updated.setTerminatedAt(patch.getTerminatedAt() != null
                ? patch.getTerminatedAt() : current.getTerminatedAt());
        return updated;
    }

    private List<ContractVersion> listVersions(Long contractId) {
        return versionMapper.selectList(Wrappers.<ContractVersion>lambdaQuery()
                .eq(ContractVersion::getContractId, contractId)
                .orderByAsc(ContractVersion::getVersionNo));
    }

    private ContractVersion latestVersion(Long contractId) {
        return versionMapper.selectOne(Wrappers.<ContractVersion>lambdaQuery()
                .eq(ContractVersion::getContractId, contractId)
                .orderByDesc(ContractVersion::getVersionNo)
                .last("LIMIT 1"));
    }

    private int nextVersionNo(Long contractId) {
        ContractVersion latest = latestVersion(contractId);
        return latest == null || latest.getVersionNo() == null ? 1 : latest.getVersionNo() + 1;
    }

    private String snapshot(Contract contract) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", ValueFormats.id(contract.getId()));
        snapshot.put("companyId", ValueFormats.id(contract.getCompanyId()));
        snapshot.put("contractCode", contract.getContractCode());
        snapshot.put("contractName", contract.getContractName());
        snapshot.put("contractType", contract.getContractType());
        snapshot.put("providerId", ValueFormats.id(contract.getProviderId()));
        snapshot.put("supplierId", ValueFormats.id(contract.getSupplierId()));
        snapshot.put("signDate", contract.getSignDate() == null ? null : contract.getSignDate().toString());
        snapshot.put("startDate", contract.getStartDate() == null ? null : contract.getStartDate().toString());
        snapshot.put("endDate", contract.getEndDate() == null ? null : contract.getEndDate().toString());
        snapshot.put("currencyCode", contract.getCurrencyCode());
        snapshot.put("contractAmount", ValueFormats.decimal(contract.getContractAmount()));
        snapshot.put("taxRate", ValueFormats.decimal(contract.getTaxRate()));
        snapshot.put("responsibleDeptId", ValueFormats.id(contract.getResponsibleDeptId()));
        snapshot.put("responsibleUserId", ValueFormats.id(contract.getResponsibleUserId()));
        snapshot.put("renewalFlag", contract.getRenewalFlag());
        snapshot.put("reminderDays", contract.getReminderDays());
        snapshot.put("status", contract.getStatus());
        snapshot.put("contractSummary", contract.getContractSummary());
        snapshot.put("terminationReason", contract.getTerminationReason());
        snapshot.put("terminatedAt", ValueFormats.dateTime(contract.getTerminatedAt()));
        snapshot.put("remark", contract.getRemark());
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception ex) {
            throw new ServiceException("合同变更快照序列化失败");
        }
    }

    private ContractVO toVO(Contract contract, List<ContractVersion> versions, OperatorContext operator) {
        ContractVO vo = new ContractVO();
        vo.setId(ValueFormats.id(contract.getId()));
        vo.setCompanyId(ValueFormats.id(contract.getCompanyId()));
        vo.setContractCode(contract.getContractCode());
        vo.setContractName(contract.getContractName());
        vo.setContractType(contract.getContractType());
        vo.setProviderId(ValueFormats.id(contract.getProviderId()));
        vo.setSupplierId(ValueFormats.id(contract.getSupplierId()));
        vo.setSignDate(contract.getSignDate() == null ? null : contract.getSignDate().toString());
        vo.setStartDate(contract.getStartDate() == null ? null : contract.getStartDate().toString());
        vo.setEndDate(contract.getEndDate() == null ? null : contract.getEndDate().toString());
        vo.setCurrencyCode(contract.getCurrencyCode());
        vo.setContractAmount(ValueFormats.decimal(contract.getContractAmount()));
        vo.setTaxRate(ValueFormats.decimal(contract.getTaxRate()));
        vo.setResponsibleDeptId(ValueFormats.id(contract.getResponsibleDeptId()));
        vo.setResponsibleUserId(ValueFormats.id(contract.getResponsibleUserId()));
        vo.setRenewalFlag(contract.getRenewalFlag());
        vo.setReminderDays(contract.getReminderDays());
        vo.setStatus(contract.getStatus());
        vo.setContractSummary(contract.getContractSummary());
        vo.setTerminationReason(contract.getTerminationReason());
        vo.setTerminatedAt(ValueFormats.dateTime(contract.getTerminatedAt()));
        vo.setRemark(contract.getRemark());
        vo.setCreatedBy(ValueFormats.id(contract.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(contract.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(contract.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(contract.getUpdatedAt()));
        vo.setAvailableActions(actionsOf(contract, operator));
        if (versions != null) {
            vo.setVersions(versions.stream().map(this::toVersionVO).collect(Collectors.toList()));
        }
        return vo;
    }

    private ContractVersionVO toVersionVO(ContractVersion version) {
        ContractVersionVO vo = new ContractVersionVO();
        vo.setId(ValueFormats.id(version.getId()));
        vo.setCompanyId(ValueFormats.id(version.getCompanyId()));
        vo.setContractId(ValueFormats.id(version.getContractId()));
        vo.setVersionNo(version.getVersionNo());
        vo.setChangeType(version.getChangeType());
        vo.setBeforeSnapshot(version.getBeforeSnapshot());
        vo.setAfterSnapshot(version.getAfterSnapshot());
        vo.setChangeReason(version.getChangeReason());
        vo.setSubmitterId(ValueFormats.id(version.getSubmitterId()));
        vo.setSubmittedAt(ValueFormats.dateTime(version.getSubmittedAt()));
        vo.setReviewerId(ValueFormats.id(version.getReviewerId()));
        vo.setReviewedAt(ValueFormats.dateTime(version.getReviewedAt()));
        vo.setReviewResult(version.getReviewResult());
        vo.setReviewComment(version.getReviewComment());
        vo.setCreatedAt(ValueFormats.dateTime(version.getCreatedAt()));
        return vo;
    }

    private List<String> actionsOf(Contract contract, OperatorContext operator) {
        List<String> actions = new ArrayList<>();
        String status = contract.getStatus();
        Long operatorId = operator.getOperatorId();
        boolean self = Objects.equals(contract.getCreatedBy(), operatorId);
        if (ContractConstants.STATUS_DRAFT.equals(status)) {
            actions.add(ContractConstants.ACTION_EDIT);
            actions.add(ContractConstants.ACTION_SUBMIT);
        } else if (ContractConstants.STATUS_PENDING.equals(status)) {
            if (!self) {
                actions.add(ContractConstants.ACTION_APPROVE);
                actions.add(ContractConstants.ACTION_REJECT);
            }
        } else if (ContractConstants.STATUS_ACTIVE.equals(status)) {
            if (!self) {
                actions.add(ContractConstants.ACTION_TERMINATE);
            }
            actions.add(ContractConstants.ACTION_CLOSE);
        } else if (ContractConstants.STATUS_EXPIRED.equals(status)
                || ContractConstants.STATUS_TERMINATED.equals(status)) {
            actions.add(ContractConstants.ACTION_CLOSE);
        } else {
            actions.add(ContractConstants.ACTION_VIEW);
        }
        return actions;
    }

    private Contract require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少合同ID");
        }
        Contract current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("合同不存在或无权访问");
        }
        return current;
    }

    private String fingerprint(String action, Long companyId, Long id, ContractUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, action, str(companyId), str(id)));
        if (request != null) {
            parts.addAll(Arrays.asList(trim(request.getContractName()), trim(request.getContractType()),
                    str(request.getProviderId()), str(request.getSupplierId()), str(request.getSignDate()),
                    str(request.getStartDate()), str(request.getEndDate()), trim(request.getCurrencyCode()),
                    str(request.getContractAmount()), str(request.getTaxRate()),
                    str(request.getResponsibleDeptId()), str(request.getResponsibleUserId()),
                    str(request.getRenewalFlag()), str(request.getReminderDays()),
                    trim(request.getContractSummary()), trim(request.getRemark()),
                    trim(request.getChangeReason())));
        }
        return RequestFingerprint.of(parts);
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
