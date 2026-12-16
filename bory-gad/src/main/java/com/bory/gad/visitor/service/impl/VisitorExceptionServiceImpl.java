package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.visitor.domain.Visitor;
import com.bory.gad.visitor.domain.VisitorException;
import com.bory.gad.visitor.dto.VisitorExceptionQuery;
import com.bory.gad.visitor.dto.VisitorExceptionRequest;
import com.bory.gad.visitor.mapper.VisitorExceptionMapper;
import com.bory.gad.visitor.mapper.VisitorMapper;
import com.bory.gad.visitor.service.VisitorExceptionService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorDateTimes;
import com.bory.gad.visitor.vo.VisitorExceptionVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 访客异常事件读写服务（05.11）。
 *
 * <p>状态机：OPEN → PROCESSING → RESOLVED → CLOSED；每次流转同事务写状态日志 + 业务变更历史。
 * 异常编号由统一编码引擎发号（GAD_VISITOR_EXCEPTION → GAD-VE-XXXXXX），不接受前端传值。
 */
@Service
public class VisitorExceptionServiceImpl implements VisitorExceptionService {

    private static final String BIZ = "VISITOR_EXCEPTION";

    private static final String BIZ_CREATE = "VISITOR_EXCEPTION_CREATE";

    private static final int PAGE_MAX_SIZE = 200;

    private static final int STATUS_REASON_MAX = 500;

    private static final int HISTORY_REASON_MAX = 1000;

    private final VisitorExceptionMapper exceptionMapper;

    private final VisitorMapper visitorMapper;

    private final CompanyScopeResolver companyScopeResolver;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final VisitorAuditSupport visitorAuditSupport;

    public VisitorExceptionServiceImpl(VisitorExceptionMapper exceptionMapper,
                                       VisitorMapper visitorMapper,
                                       CompanyScopeResolver companyScopeResolver,
                                       IdempotencyGuard idempotencyGuard,
                                       BusinessNumberGenerator numberGenerator,
                                       AuditTrail auditTrail,
                                       VisitorAuditSupport visitorAuditSupport) {
        this.exceptionMapper = exceptionMapper;
        this.visitorMapper = visitorMapper;
        this.companyScopeResolver = companyScopeResolver;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.visitorAuditSupport = visitorAuditSupport;
    }

    // ------------------------------------------------------------------ 读侧

    @Override
    @Transactional(rollbackFor = Exception.class, readOnly = true)
    public IPage<VisitorExceptionVO> page(VisitorExceptionQuery query) {
        Long companyId = query.getCompanyId();
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        LambdaQueryWrapper<VisitorException> wrapper = Wrappers.<VisitorException>lambdaQuery()
                .eq(VisitorException::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getExceptionType()), VisitorException::getExceptionType,
                        trim(query.getExceptionType()))
                .eq(StringUtils.hasText(query.getSeverity()), VisitorException::getSeverity,
                        trim(query.getSeverity()))
                .eq(StringUtils.hasText(query.getStatus()), VisitorException::getStatus,
                        trim(query.getStatus()));
        LocalDateTime dateFrom = VisitorDateTimes.parse(query.getDateFrom(), "开始日期");
        if (dateFrom != null) {
            wrapper.ge(VisitorException::getOccurredAt, dateFrom);
        }
        String dateToText = trim(query.getDateTo());
        if (StringUtils.hasText(dateToText)) {
            LocalDateTime dateTo = VisitorDateTimes.parse(dateToText, "结束日期");
            if (dateToText.length() <= 10) {
                wrapper.lt(VisitorException::getOccurredAt, dateTo.plusDays(1L));
            } else {
                wrapper.le(VisitorException::getOccurredAt, dateTo);
            }
        }
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(VisitorException::getExceptionNo, keyword)
                    .or().like(VisitorException::getDescription, keyword));
        }
        wrapper.orderByDesc(VisitorException::getOccurredAt).orderByDesc(VisitorException::getId);
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        IPage<VisitorException> source = exceptionMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Page<VisitorExceptionVO> out = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<VisitorExceptionVO> records = new ArrayList<>();
        for (VisitorException row : source.getRecords()) {
            records.add(toVO(row));
        }
        out.setRecords(records);
        return out;
    }

    @Override
    public VisitorExceptionVO detail(Long companyId, Long id) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        return toVO(require(companyId, id));
    }

    // ------------------------------------------------------------------ 写侧

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(VisitorExceptionRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        String exceptionType = ValueFormats.requireText(request.getExceptionType(), "异常类型", 32);
        String description = ValueFormats.requireText(request.getDescription(), "异常描述", 2000);
        String severity = resolveSeverity(request.getSeverity());
        String fingerprint = RequestFingerprint.of(Arrays.asList(
                String.valueOf(companyId),
                exceptionType,
                description.substring(0, Math.min(description.length(), 100)),
                String.valueOf(request.getVisitorId()),
                String.valueOf(request.getCheckinId())));
        Long replay = idempotencyGuard.findReplayResult(BIZ_CREATE, key, fingerprint);
        if (replay != null) {
            return replay;
        }
        LocalDateTime occurredAt = VisitorDateTimes.orNow(request.getOccurredAt(), "发生时间");
        String remark = ValueFormats.trimToNull(request.getRemark(), 500, "备注");
        Long visitorId = request.getVisitorId();
        if (visitorId != null) {
            Visitor visitor = visitorMapper.selectOne(Wrappers.<Visitor>lambdaQuery()
                    .eq(Visitor::getCompanyId, companyId)
                    .eq(Visitor::getId, visitorId));
            if (visitor == null) {
                throw new ServiceException("访客档案不存在");
            }
        }
        LocalDateTime now = LocalDateTime.now();
        VisitorException entity = new VisitorException();
        entity.setCompanyId(companyId);
        entity.setExceptionNo(numberGenerator.next(VisitorException.NUMBER_BUSINESS_TYPE, null));
        entity.setVisitorId(visitorId);
        entity.setAppointmentId(request.getAppointmentId());
        entity.setCheckinId(request.getCheckinId());
        entity.setExceptionType(exceptionType);
        entity.setSeverity(severity);
        entity.setDescription(description);
        entity.setOccurredAt(occurredAt);
        entity.setReportedBy(operator.getOperatorId());
        entity.setAssignedTo(request.getAssignedTo());
        entity.setStatus(VisitorException.STATUS_OPEN);
        entity.setRemark(remark);
        entity.setCreatedBy(operator.getOperatorId());
        entity.setCreatedAt(now);
        entity.setUpdatedBy(operator.getOperatorId());
        entity.setUpdatedAt(now);
        entity.setVersionNo(1);
        entity.setDelFlag("0");
        exceptionMapper.insert(entity);
        visitorAuditSupport.logBusiness(companyId, BIZ, entity.getId(), "CREATE", null, snapshot(entity), null, operator);
        idempotencyGuard.record(BIZ_CREATE, key, fingerprint, entity.getId(), companyId, operator.getOperatorId());
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void process(Long companyId, Long id, Integer version, Long assignedTo) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorException current = require(companyId, id);
        if (!VisitorException.STATUS_OPEN.equals(current.getStatus())) {
            throw new ServiceException("当前状态不允许处理，仅待处理异常可受理");
        }
        checkVersion(version, current.getVersionNo());
        Map<String, Object> before = snapshot(current);
        String fromStatus = current.getStatus();
        LocalDateTime now = LocalDateTime.now();
        current.setStatus(VisitorException.STATUS_PROCESSING);
        current.setAssignedTo(assignedTo != null ? assignedTo : operator.getOperatorId());
        current.setUpdatedBy(operator.getOperatorId());
        current.setUpdatedAt(now);
        int rows = exceptionMapper.updateById(current);
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(companyId, BIZ, id, "BUSINESS", fromStatus, current.getStatus(), "PROCESS", operator, null);
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "STATUS_CHANGE", before, snapshot(current), null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resolve(Long companyId, Long id, Integer version, String resolution) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorException current = require(companyId, id);
        if (!VisitorException.STATUS_OPEN.equals(current.getStatus())
                && !VisitorException.STATUS_PROCESSING.equals(current.getStatus())) {
            throw new ServiceException("当前状态不允许解决，仅待处理或处理中异常可解决");
        }
        String text = ValueFormats.requireText(resolution, "处理结果", 2000);
        checkVersion(version, current.getVersionNo());
        Map<String, Object> before = snapshot(current);
        String fromStatus = current.getStatus();
        LocalDateTime now = LocalDateTime.now();
        current.setStatus(VisitorException.STATUS_RESOLVED);
        current.setResolution(text);
        current.setResolvedBy(operator.getOperatorId());
        current.setResolvedAt(now);
        current.setUpdatedBy(operator.getOperatorId());
        current.setUpdatedAt(now);
        int rows = exceptionMapper.updateById(current);
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(companyId, BIZ, id, "BUSINESS", fromStatus, current.getStatus(), "RESOLVE",
                operator, truncate(text, STATUS_REASON_MAX));
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "STATUS_CHANGE", before, snapshot(current),
                truncate(text, HISTORY_REASON_MAX), operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void verify(Long companyId, Long id, Integer version, String comment) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorException current = require(companyId, id);
        if (!VisitorException.STATUS_RESOLVED.equals(current.getStatus())) {
            throw new ServiceException("当前状态不允许复核关闭，仅已解决异常可复核关闭");
        }
        String commentText = ValueFormats.trimToNull(comment, HISTORY_REASON_MAX, "复核意见");
        checkVersion(version, current.getVersionNo());
        Map<String, Object> before = snapshot(current);
        String fromStatus = current.getStatus();
        LocalDateTime now = LocalDateTime.now();
        current.setStatus(VisitorException.STATUS_CLOSED);
        current.setVerifiedBy(operator.getOperatorId());
        current.setVerifiedAt(now);
        current.setUpdatedBy(operator.getOperatorId());
        current.setUpdatedAt(now);
        int rows = exceptionMapper.updateById(current);
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(companyId, BIZ, id, "BUSINESS", fromStatus, current.getStatus(), "VERIFY",
                operator, truncate(commentText, STATUS_REASON_MAX));
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "STATUS_CHANGE", before, snapshot(current),
                commentText, operator);
    }

    // ------------------------------------------------------------------ 内部

    private VisitorException require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或异常事件ID");
        }
        VisitorException current = exceptionMapper.selectOne(Wrappers.<VisitorException>lambdaQuery()
                .eq(VisitorException::getCompanyId, companyId)
                .eq(VisitorException::getId, id));
        if (current == null) {
            throw new ServiceException("异常事件不存在或已删除");
        }
        return current;
    }

    private static String resolveSeverity(String raw) {
        String severity = ValueFormats.trimToNull(raw, 16, "严重程度");
        if (severity == null) {
            return VisitorException.SEVERITY_MEDIUM;
        }
        if (!VisitorException.SEVERITY_LOW.equals(severity)
                && !VisitorException.SEVERITY_MEDIUM.equals(severity)
                && !VisitorException.SEVERITY_HIGH.equals(severity)
                && !VisitorException.SEVERITY_CRITICAL.equals(severity)) {
            throw new ServiceException("严重程度不合法，须为 LOW/MEDIUM/HIGH/CRITICAL");
        }
        return severity;
    }

    private static void checkVersion(Integer version, Integer currentVersion) {
        if (version != null && !version.equals(currentVersion)) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
    }

    private static Map<String, Object> snapshot(VisitorException e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("exceptionNo", e.getExceptionNo());
        map.put("visitorId", e.getVisitorId());
        map.put("appointmentId", e.getAppointmentId());
        map.put("checkinId", e.getCheckinId());
        map.put("exceptionType", e.getExceptionType());
        map.put("severity", e.getSeverity());
        map.put("description", e.getDescription());
        map.put("occurredAt", e.getOccurredAt());
        map.put("reportedBy", e.getReportedBy());
        map.put("assignedTo", e.getAssignedTo());
        map.put("status", e.getStatus());
        map.put("resolution", e.getResolution());
        map.put("resolvedBy", e.getResolvedBy());
        map.put("resolvedAt", e.getResolvedAt());
        map.put("verifiedBy", e.getVerifiedBy());
        map.put("verifiedAt", e.getVerifiedAt());
        map.put("remark", e.getRemark());
        return map;
    }

    private static VisitorExceptionVO toVO(VisitorException e) {
        VisitorExceptionVO vo = new VisitorExceptionVO();
        vo.setId(ValueFormats.id(e.getId()));
        vo.setCompanyId(ValueFormats.id(e.getCompanyId()));
        vo.setExceptionNo(e.getExceptionNo());
        vo.setVisitorId(ValueFormats.id(e.getVisitorId()));
        vo.setAppointmentId(ValueFormats.id(e.getAppointmentId()));
        vo.setCheckinId(ValueFormats.id(e.getCheckinId()));
        vo.setExceptionType(e.getExceptionType());
        vo.setSeverity(e.getSeverity());
        vo.setDescription(e.getDescription());
        vo.setOccurredAt(ValueFormats.dateTime(e.getOccurredAt()));
        vo.setReportedBy(ValueFormats.id(e.getReportedBy()));
        vo.setAssignedTo(ValueFormats.id(e.getAssignedTo()));
        vo.setStatus(e.getStatus());
        vo.setResolution(e.getResolution());
        vo.setResolvedBy(ValueFormats.id(e.getResolvedBy()));
        vo.setResolvedAt(ValueFormats.dateTime(e.getResolvedAt()));
        vo.setVerifiedBy(ValueFormats.id(e.getVerifiedBy()));
        vo.setVerifiedAt(ValueFormats.dateTime(e.getVerifiedAt()));
        vo.setRemark(e.getRemark());
        vo.setCreatedBy(ValueFormats.id(e.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(e.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(e.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(e.getUpdatedAt()));
        vo.setVersion(e.getVersionNo());
        return vo;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
