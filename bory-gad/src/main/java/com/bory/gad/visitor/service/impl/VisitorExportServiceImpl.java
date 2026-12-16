package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.visitor.domain.Visitor;
import com.bory.gad.visitor.domain.VisitorDataAccessLog;
import com.bory.gad.visitor.domain.VisitorExportTask;
import com.bory.gad.visitor.dto.VisitorExportQuery;
import com.bory.gad.visitor.dto.VisitorExportRequest;
import com.bory.gad.visitor.mapper.VisitorExportTaskMapper;
import com.bory.gad.visitor.mapper.VisitorMapper;
import com.bory.gad.visitor.service.VisitorExportService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorIdentityCrypto;
import com.bory.gad.visitor.vo.VisitorExportTaskVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 访客档案导出（05.12）。
 *
 * <p>禁止导出证件号明文，无例外：字段只能取白名单（任何含 doc / identity / 证件 的字段直接拒绝），
 * 手机号仅以掩码输出（mobileMasked），结果快照与申请快照均落导出任务表。
 * 同步生成脱敏结果快照，下载有效期 7 天；到期后按 EXPIRED 展示并清空快照（不改库）。
 */
@Service
public class VisitorExportServiceImpl implements VisitorExportService {

    /** 导出创建端点的幂等业务类型 */
    private static final String BIZ_CREATE = "VISITOR_EXPORT_CREATE";

    private static final int PAGE_MAX_SIZE = 200;

    private static final int EXPORT_LIMIT = 5000;

    private static final int EXPIRES_DAYS = 7;

    private static final String MASKING_CONFIG = "{\"mobile\":\"MASKED\",\"docNo\":\"FORBIDDEN\"}";

    /** 导出字段白名单（顺序即默认导出列顺序）：永不含证件号/明文手机号 */
    private static final List<String> ALLOWED_FIELDS = Collections.unmodifiableList(Arrays.asList(
            "visitorCode", "visitorName", "unitName", "visitorCategory",
            "visitorStatus", "mobileMasked", "source", "firstVerifiedAt"));

    private final VisitorExportTaskMapper exportTaskMapper;

    private final VisitorMapper visitorMapper;

    private final CompanyScopeResolver companyScopeResolver;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    private final VisitorAuditSupport auditSupport;

    private final VisitorIdentityCrypto visitorIdentityCrypto;

    public VisitorExportServiceImpl(VisitorExportTaskMapper exportTaskMapper, VisitorMapper visitorMapper,
                                    CompanyScopeResolver companyScopeResolver, IdempotencyGuard idempotencyGuard,
                                    BusinessNumberGenerator numberGenerator, VisitorAuditSupport auditSupport,
                                    VisitorIdentityCrypto visitorIdentityCrypto) {
        this.exportTaskMapper = exportTaskMapper;
        this.visitorMapper = visitorMapper;
        this.companyScopeResolver = companyScopeResolver;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
        this.auditSupport = auditSupport;
        this.visitorIdentityCrypto = visitorIdentityCrypto;
    }

    // ------------------------------------------------------------ 读侧

    @Override
    public IPage<VisitorExportTaskVO> page(VisitorExportQuery query) {
        if (query == null || query.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), query.getCompanyId());
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LambdaQueryWrapper<VisitorExportTask> wrapper = Wrappers.<VisitorExportTask>lambdaQuery()
                .eq(VisitorExportTask::getCompanyId, query.getCompanyId())
                .eq(StringUtils.hasText(query.getExportStatus()), VisitorExportTask::getExportStatus,
                        trim(query.getExportStatus()))
                .orderByDesc(VisitorExportTask::getRequestedAt)
                .orderByDesc(VisitorExportTask::getId);
        IPage<VisitorExportTask> result = exportTaskMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Page<VisitorExportTaskVO> out = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<VisitorExportTaskVO> records = new ArrayList<>();
        for (VisitorExportTask task : result.getRecords()) {
            records.add(toVO(task, false));
        }
        out.setRecords(records);
        return out;
    }

    @Override
    public VisitorExportTaskVO detail(Long companyId, Long id) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        if (id == null) {
            throw new ServiceException("缺少导出任务ID");
        }
        VisitorExportTask task = exportTaskMapper.selectOne(Wrappers.<VisitorExportTask>lambdaQuery()
                .eq(VisitorExportTask::getCompanyId, companyId)
                .eq(VisitorExportTask::getId, id)
                .last("LIMIT 1"));
        if (task == null) {
            throw new ServiceException("记录不存在或已删除");
        }
        return toVO(task, true);
    }

    // ------------------------------------------------------------ 创建导出

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(VisitorExportRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        String exportType = request.getExportType() == null ? null : request.getExportType().trim();
        if (!VisitorExportTask.EXPORT_TYPE_VISITOR.equals(exportType)) {
            throw new ServiceException("暂只支持访客档案导出");
        }
        List<String> fields = resolveFields(request.getFields());
        Map<String, Object> querySnapshot = request.getQuerySnapshot() == null
                ? Collections.<String, Object>emptyMap() : request.getQuerySnapshot();
        String queryJson = auditSupport.toJson(querySnapshot);
        List<String> sortedFields = new ArrayList<>(fields);
        Collections.sort(sortedFields);
        String fingerprint = RequestFingerprint.of(Arrays.asList(
                String.valueOf(companyId), queryJson, String.join(",", sortedFields)));
        Long replay = idempotencyGuard.findReplayResult(BIZ_CREATE, key, fingerprint);
        if (replay != null) {
            return replay;
        }

        List<Visitor> visitors = selectVisitors(companyId, querySnapshot);
        List<LinkedHashMap<String, Object>> rows = buildRows(visitors, fields);

        LocalDateTime now = LocalDateTime.now();
        VisitorExportTask task = new VisitorExportTask();
        task.setCompanyId(companyId);
        String exportNo = numberGenerator.next(VisitorExportTask.NUMBER_BUSINESS_TYPE, null);
        task.setExportNo(exportNo);
        task.setExportType(exportType);
        task.setQuerySnapshot(queryJson);
        task.setFieldSnapshot(auditSupport.toJson(fields));
        task.setMaskingConfig(MASKING_CONFIG);
        task.setExportStatus(VisitorExportTask.STATUS_COMPLETED);
        task.setRequestedBy(operator.getOperatorId());
        task.setRequestedAt(now);
        task.setCompletedAt(now);
        task.setResultRowCount(rows.size());
        task.setResultSnapshot(auditSupport.toJson(rows));
        task.setExpiresAt(now.plusDays(EXPIRES_DAYS));
        task.setCreatedAt(now);
        task.setUpdatedAt(now);
        try {
            exportTaskMapper.insert(task);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("导出任务编号并发冲突，请刷新后重试");
        }

        auditSupport.logDataAccess(companyId, null, VisitorDataAccessLog.DATA_PROFILE,
                VisitorDataAccessLog.ACTION_EXPORT,
                "导出任务 " + exportNo + "，行数 " + rows.size(), operator);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("exportNo", exportNo);
        after.put("rowCount", rows.size());
        auditSupport.logBusiness(companyId, VisitorExportTask.NUMBER_BUSINESS_TYPE, task.getId(), "CREATE",
                null, after, null, operator);
        idempotencyGuard.record(BIZ_CREATE, key, fingerprint, task.getId(), companyId, operator.getOperatorId());
        return task.getId();
    }

    // ------------------------------------------------------------ 内部

    /** 字段白名单校验：空取全部白名单；任何非白名单或含证件/身份类字样的字段名直接拒绝。 */
    private List<String> resolveFields(List<String> requested) {
        if (requested == null || requested.isEmpty()) {
            return new ArrayList<>(ALLOWED_FIELDS);
        }
        List<String> resolved = new ArrayList<>();
        for (String raw : requested) {
            String field = raw == null ? null : raw.trim();
            if (!StringUtils.hasText(field)) {
                throw new ServiceException("导出字段不允许：");
            }
            String lower = field.toLowerCase(Locale.ROOT);
            if (lower.contains("doc") || lower.contains("identity") || field.contains("证件")
                    || !ALLOWED_FIELDS.contains(field)) {
                throw new ServiceException("导出字段不允许：" + field);
            }
            if (!resolved.contains(field)) {
                resolved.add(field);
            }
        }
        return resolved;
    }

    /** 按查询快照筛选访客档案（有效/合并档案均由 querySnapshot.visitorStatus 控制，默认全部未删）。 */
    private List<Visitor> selectVisitors(Long companyId, Map<String, Object> querySnapshot) {
        String keyword = snapshotText(querySnapshot, "keyword");
        String visitorCategory = snapshotText(querySnapshot, "visitorCategory");
        String visitorStatus = snapshotText(querySnapshot, "visitorStatus");
        String source = snapshotText(querySnapshot, "source");
        LambdaQueryWrapper<Visitor> wrapper = Wrappers.<Visitor>lambdaQuery()
                .eq(Visitor::getCompanyId, companyId)
                .eq(StringUtils.hasText(visitorCategory), Visitor::getVisitorCategory, visitorCategory)
                .eq(StringUtils.hasText(visitorStatus), Visitor::getVisitorStatus, visitorStatus)
                .eq(StringUtils.hasText(source), Visitor::getSource, source);
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(Visitor::getVisitorName, keyword)
                    .or().like(Visitor::getVisitorCode, keyword)
                    .or().like(Visitor::getUnitName, keyword));
        }
        wrapper.orderByAsc(Visitor::getId).last("LIMIT " + EXPORT_LIMIT);
        return visitorMapper.selectList(wrapper);
    }

    private List<LinkedHashMap<String, Object>> buildRows(List<Visitor> visitors, List<String> fields) {
        List<LinkedHashMap<String, Object>> rows = new ArrayList<>();
        for (Visitor visitor : visitors) {
            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            for (String field : fields) {
                switch (field) {
                    case "visitorCode":
                        row.put(field, visitor.getVisitorCode());
                        break;
                    case "visitorName":
                        row.put(field, visitor.getVisitorName());
                        break;
                    case "unitName":
                        row.put(field, visitor.getUnitName());
                        break;
                    case "visitorCategory":
                        row.put(field, visitor.getVisitorCategory());
                        break;
                    case "visitorStatus":
                        row.put(field, visitor.getVisitorStatus());
                        break;
                    case "mobileMasked":
                        row.put(field, maskedMobile(visitor.getMobileEnc()));
                        break;
                    case "source":
                        row.put(field, visitor.getSource());
                        break;
                    case "firstVerifiedAt":
                        row.put(field, ValueFormats.dateTime(visitor.getFirstVerifiedAt()));
                        break;
                    default:
                        break;
                }
            }
            rows.add(row);
        }
        return rows;
    }

    private String maskedMobile(String mobileEnc) {
        if (!StringUtils.hasText(mobileEnc)) {
            return null;
        }
        return visitorIdentityCrypto.maskMobile(visitorIdentityCrypto.decryptSecret(mobileEnc));
    }

    private static String snapshotText(Map<String, Object> snapshot, String key) {
        Object value = snapshot.get(key);
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static VisitorExportTaskVO toVO(VisitorExportTask task, boolean includeResult) {
        VisitorExportTaskVO vo = new VisitorExportTaskVO();
        vo.setId(ValueFormats.id(task.getId()));
        vo.setCompanyId(ValueFormats.id(task.getCompanyId()));
        vo.setExportNo(task.getExportNo());
        vo.setExportType(task.getExportType());
        vo.setQuerySnapshot(task.getQuerySnapshot());
        vo.setFieldSnapshot(task.getFieldSnapshot());
        vo.setMaskingConfig(task.getMaskingConfig());
        boolean expired = VisitorExportTask.STATUS_COMPLETED.equals(task.getExportStatus())
                && task.getExpiresAt() != null
                && task.getExpiresAt().isBefore(LocalDateTime.now());
        vo.setExportStatus(expired ? VisitorExportTask.STATUS_EXPIRED : task.getExportStatus());
        vo.setRequestedBy(ValueFormats.id(task.getRequestedBy()));
        vo.setRequestedAt(ValueFormats.dateTime(task.getRequestedAt()));
        vo.setCompletedAt(ValueFormats.dateTime(task.getCompletedAt()));
        vo.setFileRelationId(ValueFormats.id(task.getFileRelationId()));
        vo.setExpiresAt(ValueFormats.dateTime(task.getExpiresAt()));
        vo.setFailureReason(task.getFailureReason());
        vo.setResultRowCount(task.getResultRowCount());
        vo.setResultSnapshot(includeResult && !expired ? task.getResultSnapshot() : null);
        vo.setCreatedAt(ValueFormats.dateTime(task.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(task.getUpdatedAt()));
        return vo;
    }
}
