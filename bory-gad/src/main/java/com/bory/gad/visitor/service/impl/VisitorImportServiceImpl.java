package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.visitor.domain.Visitor;
import com.bory.gad.visitor.domain.VisitorImportBatch;
import com.bory.gad.visitor.domain.VisitorImportLine;
import com.bory.gad.visitor.dto.VisitorImportBatchRequest;
import com.bory.gad.visitor.dto.VisitorImportQuery;
import com.bory.gad.visitor.dto.VisitorImportRowInput;
import com.bory.gad.visitor.mapper.VisitorImportBatchMapper;
import com.bory.gad.visitor.mapper.VisitorImportLineMapper;
import com.bory.gad.visitor.mapper.VisitorMapper;
import com.bory.gad.visitor.service.VisitorImportService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorIdentityCrypto;
import com.bory.gad.visitor.vo.VisitorImportBatchVO;
import com.bory.gad.visitor.vo.VisitorImportLineVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 访客历史台账导入（05.12）：上传预检 → 人工确认落档 / 取消。
 *
 * <p>只允许低敏字段（姓名/单位/手机号/分类），结构上无证件号通道（D09）。
 * 上传阶段逐行校验并落 gad_visitor_import_line（VALID / INVALID）；
 * 确认阶段把 VALID 行生成 source = LEGACY_IMPORT 的访客档案并回填 target_visitor_id。
 * 手机号仅以密文 + 摘要落访客档案，导出/明细中的原始行快照仅用于迁移追溯。
 */
@Service
public class VisitorImportServiceImpl implements VisitorImportService {

    /** 上传预检创建端点的幂等业务类型（仅「创建」端点要求幂等键） */
    private static final String BIZ_PRECHECK = "VISITOR_IMPORT_PRECHECK";

    private static final int MAX_ROWS = 2000;

    private static final int PAGE_MAX_SIZE = 200;

    private static final String DEFAULT_CATEGORY = Visitor.CATEGORY_OTHER;

    private static final Set<String> ALLOWED_CATEGORIES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            Visitor.CATEGORY_CUSTOMER, Visitor.CATEGORY_SUPPLIER, Visitor.CATEGORY_PARTNER,
            Visitor.CATEGORY_GOVERNMENT, Visitor.CATEGORY_OTHER)));

    private static final Pattern MOBILE_PATTERN = Pattern.compile("^[0-9+*-]{5,20}$");

    private final VisitorImportBatchMapper batchMapper;

    private final VisitorImportLineMapper lineMapper;

    private final VisitorMapper visitorMapper;

    private final CompanyScopeResolver companyScopeResolver;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    private final VisitorAuditSupport auditSupport;

    private final AuditTrail auditTrail;

    private final VisitorIdentityCrypto visitorIdentityCrypto;

    private final ObjectMapper objectMapper;

    public VisitorImportServiceImpl(VisitorImportBatchMapper batchMapper, VisitorImportLineMapper lineMapper,
                                    VisitorMapper visitorMapper, CompanyScopeResolver companyScopeResolver,
                                    IdempotencyGuard idempotencyGuard, BusinessNumberGenerator numberGenerator,
                                    VisitorAuditSupport auditSupport, AuditTrail auditTrail,
                                    VisitorIdentityCrypto visitorIdentityCrypto, ObjectMapper objectMapper) {
        this.batchMapper = batchMapper;
        this.lineMapper = lineMapper;
        this.visitorMapper = visitorMapper;
        this.companyScopeResolver = companyScopeResolver;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
        this.auditSupport = auditSupport;
        this.auditTrail = auditTrail;
        this.visitorIdentityCrypto = visitorIdentityCrypto;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 读侧

    @Override
    public IPage<VisitorImportBatchVO> page(VisitorImportQuery query) {
        if (query == null || query.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), query.getCompanyId());
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LambdaQueryWrapper<VisitorImportBatch> wrapper = Wrappers.<VisitorImportBatch>lambdaQuery()
                .eq(VisitorImportBatch::getCompanyId, query.getCompanyId())
                .eq(StringUtils.hasText(query.getStatus()), VisitorImportBatch::getBatchStatus, trim(query.getStatus()))
                .orderByDesc(VisitorImportBatch::getUploadedAt)
                .orderByDesc(VisitorImportBatch::getId);
        IPage<VisitorImportBatch> result = batchMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Page<VisitorImportBatchVO> out = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<VisitorImportBatchVO> records = new ArrayList<>();
        for (VisitorImportBatch batch : result.getRecords()) {
            records.add(toBatchVO(batch, null));
        }
        out.setRecords(records);
        return out;
    }

    @Override
    public VisitorImportBatchVO detail(Long companyId, Long id) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        VisitorImportBatch batch = requireBatch(companyId, id);
        List<VisitorImportLine> lines = lineMapper.selectList(Wrappers.<VisitorImportLine>lambdaQuery()
                .eq(VisitorImportLine::getCompanyId, companyId)
                .eq(VisitorImportLine::getBatchId, batch.getId())
                .orderByAsc(VisitorImportLine::getLineNo));
        List<VisitorImportLineVO> lineVOs = new ArrayList<>();
        for (VisitorImportLine line : lines) {
            lineVOs.add(toLineVO(line));
        }
        return toBatchVO(batch, lineVOs);
    }

    // ------------------------------------------------------------ 上传预检

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(VisitorImportBatchRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        List<VisitorImportRowInput> rows = request.getRows();
        if (rows == null || rows.isEmpty()) {
            throw new ServiceException("导入行不能为空");
        }
        if (rows.size() > MAX_ROWS) {
            throw new ServiceException("单批最多 " + MAX_ROWS + " 行");
        }
        String firstVisitorName = rows.get(0) == null ? null : rows.get(0).getVisitorName();
        String lastVisitorName = rows.get(rows.size() - 1) == null ? null : rows.get(rows.size() - 1).getVisitorName();
        String fingerprint = RequestFingerprint.of(Arrays.asList(
                String.valueOf(companyId),
                String.valueOf(rows.size()),
                firstVisitorName,
                lastVisitorName));
        Long replay = idempotencyGuard.findReplayResult(BIZ_PRECHECK, key, fingerprint);
        if (replay != null) {
            return replay;
        }

        LocalDateTime now = LocalDateTime.now();
        VisitorImportBatch batch = new VisitorImportBatch();
        batch.setCompanyId(companyId);
        batch.setBatchNo(numberGenerator.next(VisitorImportBatch.NUMBER_BUSINESS_TYPE, null));
        batch.setFileRelationId(request.getFileRelationId());
        batch.setImportType(VisitorImportBatch.IMPORT_TYPE_VISITOR);
        batch.setTotalCount(rows.size());
        batch.setSuccessCount(0);
        batch.setFailureCount(0);
        batch.setBatchStatus(VisitorImportBatch.STATUS_UPLOADED);
        batch.setUploadedBy(operator.getOperatorId());
        batch.setUploadedAt(now);
        batch.setCreatedAt(now);
        batch.setUpdatedAt(now);
        batch.setVersionNo(1);
        try {
            batchMapper.insert(batch);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("导入批次号并发冲突，请刷新后重试");
        }
        Long batchId = batch.getId();

        int valid = 0;
        int invalid = 0;
        Set<Integer> lineNos = new HashSet<>();
        for (int index = 0; index < rows.size(); index++) {
            VisitorImportRowInput row = rows.get(index);
            int lineNo = row != null && row.getLineNo() != null ? row.getLineNo() : index + 1;
            if (!lineNos.add(lineNo)) {
                throw new ServiceException("导入行号重复：" + lineNo);
            }
            Map<String, Object> source = new LinkedHashMap<>();
            source.put("lineNo", row == null ? null : row.getLineNo());
            source.put("sourceKey", row == null ? null : row.getSourceKey());
            source.put("visitorName", row == null ? null : row.getVisitorName());
            source.put("unitName", row == null ? null : row.getUnitName());
            source.put("mobile", row == null ? null : row.getMobile());
            source.put("visitorCategory", row == null ? null : row.getVisitorCategory());

            Map<String, Object> normalized = new LinkedHashMap<>();
            String errorMessage;
            if (row == null) {
                errorMessage = "导入行不能为空";
            } else {
                errorMessage = validateRow(row, normalized);
            }
            boolean validLine = errorMessage == null;

            VisitorImportLine line = new VisitorImportLine();
            line.setCompanyId(companyId);
            line.setBatchId(batchId);
            line.setLineNo(lineNo);
            line.setSourceKey(row == null ? null : ValueFormats.trimToNull(row.getSourceKey(), 128, "来源记录键"));
            line.setSourceSnapshot(auditSupport.toJson(source));
            line.setNormalizedSnapshot(validLine ? auditSupport.toJson(normalized) : null);
            line.setLineStatus(validLine ? VisitorImportLine.STATUS_VALID : VisitorImportLine.STATUS_INVALID);
            line.setErrorMessage(errorMessage);
            line.setIdempotencyKey(batchId + ":" + lineNo);
            line.setCreatedAt(now);
            line.setUpdatedAt(now);
            try {
                lineMapper.insert(line);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("导入行重复");
            }
            if (validLine) {
                valid++;
            } else {
                invalid++;
            }
        }

        batch.setSuccessCount(valid);
        batch.setFailureCount(invalid);
        batch.setBatchStatus(VisitorImportBatch.STATUS_PRECHECKED);
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("valid", valid);
        summary.put("invalid", invalid);
        batch.setResultSummary(auditSupport.toJson(summary));
        batch.setUpdatedAt(LocalDateTime.now());
        int updated = batchMapper.updateById(batch);
        OptimisticLockUtils.checkUpdated(updated, "导入批次");

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("batchNo", batch.getBatchNo());
        after.put("batchStatus", batch.getBatchStatus());
        after.put("totalCount", batch.getTotalCount());
        after.put("successCount", valid);
        after.put("failureCount", invalid);
        auditSupport.logBusiness(companyId, VisitorImportBatch.NUMBER_BUSINESS_TYPE, batchId, "CREATE",
                null, after, null, operator);
        auditTrail.logStatus(companyId, VisitorImportBatch.NUMBER_BUSINESS_TYPE, batchId, "BUSINESS",
                VisitorImportBatch.STATUS_UPLOADED, VisitorImportBatch.STATUS_PRECHECKED, "PRECHECK", operator, null);
        idempotencyGuard.record(BIZ_PRECHECK, key, fingerprint, batchId, companyId, operator.getOperatorId());
        return batchId;
    }

    // ------------------------------------------------------------ 确认导入

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long companyId, Long id, Integer version) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorImportBatch batch = requireBatch(companyId, id);
        if (!VisitorImportBatch.STATUS_PRECHECKED.equals(batch.getBatchStatus())) {
            throw new ServiceException("当前批次状态不允许确认导入");
        }
        OptimisticLockUtils.requireVersion(version, "导入批次");
        if (!version.equals(batch.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        List<VisitorImportLine> validLines = lineMapper.selectList(Wrappers.<VisitorImportLine>lambdaQuery()
                .eq(VisitorImportLine::getCompanyId, companyId)
                .eq(VisitorImportLine::getBatchId, batch.getId())
                .eq(VisitorImportLine::getLineStatus, VisitorImportLine.STATUS_VALID)
                .orderByAsc(VisitorImportLine::getLineNo));

        LocalDateTime now = LocalDateTime.now();
        int imported = 0;
        for (VisitorImportLine line : validLines) {
            Map<String, Object> normalized = parseNormalized(line);
            String visitorName = text(normalized.get("visitorName"));
            if (!StringUtils.hasText(visitorName)) {
                throw new ServiceException("导入行标准化数据缺失：" + line.getLineNo());
            }
            String unitName = text(normalized.get("unitName"));
            String visitorCategory = text(normalized.get("visitorCategory"));
            String mobile = text(normalized.get("mobile"));

            Visitor visitor = new Visitor();
            visitor.setCompanyId(companyId);
            visitor.setVisitorCode(numberGenerator.next(Visitor.NUMBER_BUSINESS_TYPE, null));
            visitor.setVisitorName(visitorName);
            visitor.setUnitName(unitName);
            visitor.setVisitorCategory(StringUtils.hasText(visitorCategory) ? visitorCategory : DEFAULT_CATEGORY);
            if (StringUtils.hasText(mobile)) {
                visitor.setMobileEnc(visitorIdentityCrypto.encryptSecret(mobile));
                visitor.setMobileHash(visitorIdentityCrypto.hashMobile(mobile));
            }
            visitor.setVisitorStatus(Visitor.STATUS_ACTIVE);
            visitor.setSource(Visitor.SOURCE_LEGACY_IMPORT);
            visitor.setFirstVerifiedAt(null);
            String remark = "历史台账导入批次 " + batch.getBatchNo();
            visitor.setRemark(remark.length() > 500 ? remark.substring(0, 500) : remark);
            visitor.setCreatedBy(operator.getOperatorId());
            visitor.setCreatedAt(now);
            visitor.setUpdatedBy(operator.getOperatorId());
            visitor.setUpdatedAt(now);
            visitor.setVersionNo(1);
            visitor.setDelFlag("0");
            try {
                visitorMapper.insert(visitor);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("访客编码并发冲突，请刷新后重试");
            }

            line.setLineStatus(VisitorImportLine.STATUS_IMPORTED);
            line.setTargetVisitorId(visitor.getId());
            line.setErrorMessage(null);
            line.setUpdatedAt(now);
            int lineUpdated = lineMapper.updateById(line);
            if (lineUpdated == 0) {
                throw new ServiceException("导入行更新失败，请刷新后重试");
            }
            imported++;
        }

        Long invalidCount = lineMapper.selectCount(Wrappers.<VisitorImportLine>lambdaQuery()
                .eq(VisitorImportLine::getCompanyId, companyId)
                .eq(VisitorImportLine::getBatchId, batch.getId())
                .eq(VisitorImportLine::getLineStatus, VisitorImportLine.STATUS_INVALID));
        int invalid = invalidCount == null ? 0 : invalidCount.intValue();

        Map<String, Object> before = new LinkedHashMap<>();
        before.put("batchStatus", batch.getBatchStatus());
        before.put("totalCount", batch.getTotalCount());
        before.put("successCount", batch.getSuccessCount());
        before.put("failureCount", batch.getFailureCount());

        batch.setSuccessCount(imported);
        batch.setFailureCount(invalid);
        batch.setBatchStatus(VisitorImportBatch.STATUS_COMPLETED);
        batch.setConfirmedBy(operator.getOperatorId());
        batch.setConfirmedAt(now);
        batch.setCompletedAt(now);
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("imported", imported);
        summary.put("invalid", invalid);
        batch.setResultSummary(auditSupport.toJson(summary));
        batch.setUpdatedAt(LocalDateTime.now());
        int updated = batchMapper.updateById(batch);
        OptimisticLockUtils.checkUpdated(updated, "导入批次");

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("batchStatus", batch.getBatchStatus());
        after.put("imported", imported);
        after.put("invalid", invalid);
        auditSupport.logBusiness(companyId, VisitorImportBatch.NUMBER_BUSINESS_TYPE, batch.getId(), "CONFIRM",
                before, after, null, operator);
        auditTrail.logStatus(companyId, VisitorImportBatch.NUMBER_BUSINESS_TYPE, batch.getId(), "BUSINESS",
                VisitorImportBatch.STATUS_PRECHECKED, VisitorImportBatch.STATUS_COMPLETED, "CONFIRM", operator, null);
    }

    // ------------------------------------------------------------ 取消批次

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long companyId, Long id, Integer version) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorImportBatch batch = requireBatch(companyId, id);
        String fromStatus = batch.getBatchStatus();
        if (!VisitorImportBatch.STATUS_UPLOADED.equals(fromStatus)
                && !VisitorImportBatch.STATUS_PRECHECKED.equals(fromStatus)) {
            throw new ServiceException("当前批次状态不允许取消");
        }
        OptimisticLockUtils.requireVersion(version, "导入批次");
        if (!version.equals(batch.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }

        Map<String, Object> before = new LinkedHashMap<>();
        before.put("batchStatus", fromStatus);
        batch.setBatchStatus(VisitorImportBatch.STATUS_CANCELLED);
        batch.setUpdatedAt(LocalDateTime.now());
        int updated = batchMapper.updateById(batch);
        OptimisticLockUtils.checkUpdated(updated, "导入批次");

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("batchStatus", batch.getBatchStatus());
        auditSupport.logBusiness(companyId, VisitorImportBatch.NUMBER_BUSINESS_TYPE, batch.getId(), "CANCEL",
                before, after, null, operator);
        auditTrail.logStatus(companyId, VisitorImportBatch.NUMBER_BUSINESS_TYPE, batch.getId(), "BUSINESS",
                fromStatus, VisitorImportBatch.STATUS_CANCELLED, "CANCEL", operator, null);
    }

    // ------------------------------------------------------------ 内部

    private VisitorImportBatch requireBatch(Long companyId, Long id) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        if (id == null) {
            throw new ServiceException("缺少导入批次ID");
        }
        VisitorImportBatch batch = batchMapper.selectOne(Wrappers.<VisitorImportBatch>lambdaQuery()
                .eq(VisitorImportBatch::getCompanyId, companyId)
                .eq(VisitorImportBatch::getId, id)
                .last("LIMIT 1"));
        if (batch == null) {
            throw new ServiceException("记录不存在或已删除");
        }
        return batch;
    }

    /**
     * 单行预检：返回 null 表示有效并填充 normalized；否则返回中文错误信息。
     * 严格限低敏字段：姓名（必填 ≤128）、分类（5 枚举，空默认 OTHER）、单位（≤255）、手机号（格式校验）。
     */
    private String validateRow(VisitorImportRowInput row, Map<String, Object> normalized) {
        String visitorName = row.getVisitorName() == null ? null : row.getVisitorName().trim();
        if (visitorName == null || visitorName.isEmpty()) {
            return "访客姓名不能为空";
        }
        if (visitorName.length() > 128) {
            return "访客姓名超长";
        }
        String category = row.getVisitorCategory() == null ? null : row.getVisitorCategory().trim();
        if (category == null || category.isEmpty()) {
            category = DEFAULT_CATEGORY;
        } else if (!ALLOWED_CATEGORIES.contains(category)) {
            return "访客分类不合法";
        }
        String unitName = row.getUnitName() == null ? null : row.getUnitName().trim();
        if (unitName != null && unitName.isEmpty()) {
            unitName = null;
        }
        if (unitName != null && unitName.length() > 255) {
            return "所属单位超长";
        }
        String mobile = row.getMobile() == null ? null : row.getMobile().trim();
        if (mobile != null && mobile.isEmpty()) {
            mobile = null;
        }
        if (mobile != null) {
            mobile = visitorIdentityCrypto.normalizeMobile(mobile);
            if (mobile == null || !MOBILE_PATTERN.matcher(mobile).matches()) {
                return "手机号格式不正确";
            }
        }
        normalized.put("visitorName", visitorName);
        if (unitName != null) {
            normalized.put("unitName", unitName);
        }
        if (mobile != null) {
            normalized.put("mobile", mobile);
        }
        normalized.put("visitorCategory", category);
        return null;
    }

    private Map<String, Object> parseNormalized(VisitorImportLine line) {
        String json = line.getNormalizedSnapshot();
        if (!StringUtils.hasText(json)) {
            throw new ServiceException("导入行标准化数据缺失：" + line.getLineNo());
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(json, new TypeReference<Map<String, Object>>() { });
            if (parsed == null) {
                throw new ServiceException("导入行标准化数据缺失：" + line.getLineNo());
            }
            return parsed;
        } catch (ServiceException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new ServiceException("导入行标准化数据解析失败：" + line.getLineNo());
        }
    }

    private static String text(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static VisitorImportBatchVO toBatchVO(VisitorImportBatch batch, List<VisitorImportLineVO> lines) {
        VisitorImportBatchVO vo = new VisitorImportBatchVO();
        vo.setId(ValueFormats.id(batch.getId()));
        vo.setCompanyId(ValueFormats.id(batch.getCompanyId()));
        vo.setBatchNo(batch.getBatchNo());
        vo.setFileRelationId(ValueFormats.id(batch.getFileRelationId()));
        vo.setImportType(batch.getImportType());
        vo.setTotalCount(batch.getTotalCount());
        vo.setSuccessCount(batch.getSuccessCount());
        vo.setFailureCount(batch.getFailureCount());
        vo.setBatchStatus(batch.getBatchStatus());
        vo.setUploadedBy(ValueFormats.id(batch.getUploadedBy()));
        vo.setUploadedAt(ValueFormats.dateTime(batch.getUploadedAt()));
        vo.setConfirmedBy(ValueFormats.id(batch.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(batch.getConfirmedAt()));
        vo.setCompletedAt(ValueFormats.dateTime(batch.getCompletedAt()));
        vo.setResultSummary(batch.getResultSummary());
        vo.setCreatedAt(ValueFormats.dateTime(batch.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(batch.getUpdatedAt()));
        vo.setVersion(batch.getVersionNo());
        vo.setLines(lines);
        return vo;
    }

    private static VisitorImportLineVO toLineVO(VisitorImportLine line) {
        VisitorImportLineVO vo = new VisitorImportLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setBatchId(ValueFormats.id(line.getBatchId()));
        vo.setLineNo(line.getLineNo());
        vo.setSourceKey(line.getSourceKey());
        vo.setSourceSnapshot(line.getSourceSnapshot());
        vo.setNormalizedSnapshot(line.getNormalizedSnapshot());
        vo.setTargetVisitorId(ValueFormats.id(line.getTargetVisitorId()));
        vo.setLineStatus(line.getLineStatus());
        vo.setErrorMessage(line.getErrorMessage());
        return vo;
    }
}
