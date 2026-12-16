package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.visitor.domain.VisitorCheckin;
import com.bory.gad.visitor.domain.VisitorExtension;
import com.bory.gad.visitor.dto.ExtensionQuery;
import com.bory.gad.visitor.dto.ExtensionRequest;
import com.bory.gad.visitor.mapper.VisitorCheckinMapper;
import com.bory.gad.visitor.mapper.VisitorExtensionMapper;
import com.bory.gad.visitor.service.VisitorExtensionService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorDateTimes;
import com.bory.gad.visitor.vo.ExtensionVO;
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
 * 访客延期离厂申请与确认（GAD-05 05.10）。
 *
 * <p>PENDING → APPROVED/REJECTED；批准后把到访登记的 expected_leave_at 延长到 requested_leave_at。
 */
@Service
public class VisitorExtensionServiceImpl implements VisitorExtensionService {

    private static final String BIZ = VisitorExtension.BUSINESS_TYPE;

    private static final String IDEM_CREATE = "VISITOR_EXTENSION_CREATE";

    private static final String LABEL = "延期申请";

    private static final int PAGE_MAX_SIZE = 200;

    private final VisitorExtensionMapper extensionMapper;

    private final VisitorCheckinMapper checkinMapper;

    private final CompanyScopeResolver companyScopeResolver;

    private final IdempotencyGuard idempotencyGuard;

    private final AuditTrail auditTrail;

    private final VisitorAuditSupport visitorAuditSupport;

    public VisitorExtensionServiceImpl(VisitorExtensionMapper extensionMapper,
                                       VisitorCheckinMapper checkinMapper,
                                       CompanyScopeResolver companyScopeResolver,
                                       IdempotencyGuard idempotencyGuard,
                                       AuditTrail auditTrail,
                                       VisitorAuditSupport visitorAuditSupport) {
        this.extensionMapper = extensionMapper;
        this.checkinMapper = checkinMapper;
        this.companyScopeResolver = companyScopeResolver;
        this.idempotencyGuard = idempotencyGuard;
        this.auditTrail = auditTrail;
        this.visitorAuditSupport = visitorAuditSupport;
    }

    // ------------------------------------------------------------ 读

    @Override
    public IPage<ExtensionVO> page(ExtensionQuery query) {
        Long companyId = query.getCompanyId();
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LambdaQueryWrapper<VisitorExtension> wrapper = Wrappers.<VisitorExtension>lambdaQuery()
                .eq(VisitorExtension::getCompanyId, companyId)
                .eq(query.getCheckinId() != null, VisitorExtension::getCheckinId, query.getCheckinId())
                .eq(StringUtils.hasText(query.getStatus()), VisitorExtension::getStatus,
                        query.getStatus() == null ? null : query.getStatus().trim())
                .orderByDesc(VisitorExtension::getCreatedAt)
                .orderByDesc(VisitorExtension::getId);
        IPage<VisitorExtension> result = extensionMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Page<ExtensionVO> out = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<ExtensionVO> records = new ArrayList<>();
        for (VisitorExtension row : result.getRecords()) {
            records.add(toVO(row));
        }
        out.setRecords(records);
        return out;
    }

    // ------------------------------------------------------------ 写

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(ExtensionRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long checkinId = ValueFormats.requireId(request.getCheckinId(), "到访登记");
        LocalDateTime requestedLeaveAt = VisitorDateTimes.require(request.getRequestedLeaveAt(), "申请延期时间");
        String extensionReason = ValueFormats.requireText(request.getExtensionReason(), "延期原因", 1000);

        String key = idempotencyGuard.requireKey(idempotencyKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(
                str(companyId), str(checkinId), ValueFormats.dateTime(requestedLeaveAt), extensionReason));
        Long replay = idempotencyGuard.findReplayResult(IDEM_CREATE, key, fingerprint);
        if (replay != null) {
            return replay;
        }
        VisitorCheckin checkin = checkinMapper.selectOne(Wrappers.<VisitorCheckin>lambdaQuery()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(VisitorCheckin::getId, checkinId));
        if (checkin == null) {
            throw new ServiceException("到访登记不存在");
        }
        if (!VisitorCheckin.STATUS_CHECKED_IN.equals(checkin.getStatus())
                && !VisitorCheckin.STATUS_IN_SITE.equals(checkin.getStatus())) {
            throw new ServiceException("当前到访状态不允许申请延期");
        }
        LocalDateTime originalLeaveAt = checkin.getExpectedLeaveAt();
        LocalDateTime baseline = originalLeaveAt != null ? originalLeaveAt : LocalDateTime.now();
        if (!requestedLeaveAt.isAfter(baseline)) {
            throw new ServiceException("延期时间必须晚于原预计离开时间");
        }

        LocalDateTime now = LocalDateTime.now();
        VisitorExtension entity = new VisitorExtension();
        entity.setCompanyId(companyId);
        entity.setCheckinId(checkinId);
        entity.setOriginalLeaveAt(originalLeaveAt);
        entity.setRequestedLeaveAt(requestedLeaveAt);
        entity.setExtensionReason(extensionReason);
        entity.setRequestedBy(operator.getOperatorId());
        entity.setStatus(VisitorExtension.STATUS_PENDING);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        entity.setVersionNo(1);
        extensionMapper.insert(entity);
        visitorAuditSupport.logBusiness(companyId, BIZ, entity.getId(), "CREATE", null,
                snapshot(entity), null, operator);
        idempotencyGuard.record(IDEM_CREATE, key, fingerprint, entity.getId(), companyId,
                operator.getOperatorId());
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long companyId, Long id, Integer version, String decision, String comment) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String confirmResult = ValueFormats.requireText(decision, "确认结果", 20);
        if (!VisitorExtension.STATUS_APPROVED.equals(confirmResult)
                && !VisitorExtension.STATUS_REJECTED.equals(confirmResult)) {
            throw new ServiceException("确认结果只能为 APPROVED 或 REJECTED");
        }
        String confirmComment = ValueFormats.trimToNull(comment, 500, "确认意见");
        VisitorExtension current = require(companyId, id);
        if (!VisitorExtension.STATUS_PENDING.equals(current.getStatus())) {
            throw new ServiceException("当前状态不允许确认延期");
        }
        OptimisticLockUtils.requireVersion(version, LABEL);
        if (!version.equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = extensionMapper.update(null, Wrappers.<VisitorExtension>lambdaUpdate()
                .eq(VisitorExtension::getCompanyId, companyId)
                .eq(VisitorExtension::getId, id)
                .eq(VisitorExtension::getVersionNo, version)
                .eq(VisitorExtension::getStatus, VisitorExtension.STATUS_PENDING)
                .set(VisitorExtension::getConfirmResult, confirmResult)
                .set(VisitorExtension::getConfirmedBy, operator.getOperatorId())
                .set(VisitorExtension::getConfirmedAt, now)
                .set(VisitorExtension::getStatus, confirmResult)
                .set(VisitorExtension::getUpdatedAt, now)
                .setSql("version_no = version_no + 1"));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        if (VisitorExtension.STATUS_APPROVED.equals(confirmResult)) {
            VisitorCheckin checkin = checkinMapper.selectOne(Wrappers.<VisitorCheckin>lambdaQuery()
                    .eq(VisitorCheckin::getCompanyId, companyId)
                    .eq(VisitorCheckin::getId, current.getCheckinId()));
            if (checkin == null
                    || (!VisitorCheckin.STATUS_CHECKED_IN.equals(checkin.getStatus())
                    && !VisitorCheckin.STATUS_IN_SITE.equals(checkin.getStatus()))) {
                throw new ServiceException("到访已结束，不能延期");
            }
            int checkinRows = checkinMapper.update(null, Wrappers.<VisitorCheckin>lambdaUpdate()
                    .eq(VisitorCheckin::getCompanyId, companyId)
                    .eq(VisitorCheckin::getId, current.getCheckinId())
                    .in(VisitorCheckin::getStatus, VisitorCheckin.STATUS_CHECKED_IN,
                            VisitorCheckin.STATUS_IN_SITE)
                    .set(VisitorCheckin::getExpectedLeaveAt, current.getRequestedLeaveAt())
                    .set(VisitorCheckin::getUpdatedBy, operator.getOperatorId())
                    .set(VisitorCheckin::getUpdatedAt, now)
                    .setSql("version_no = version_no + 1"));
            if (checkinRows == 0) {
                throw new ServiceException("到访已结束，不能延期");
            }
        }
        String action = VisitorExtension.STATUS_APPROVED.equals(confirmResult) ? "APPROVE" : "REJECT";
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, current.getStatus(),
                confirmResult, action, operator, confirmComment);
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "UPDATE", snapshot(current),
                snapshot(require(companyId, id)), confirmComment, operator);
    }

    // ------------------------------------------------------------ 内部

    private VisitorExtension require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或延期申请ID");
        }
        VisitorExtension current = extensionMapper.selectOne(Wrappers.<VisitorExtension>lambdaQuery()
                .eq(VisitorExtension::getCompanyId, companyId)
                .eq(VisitorExtension::getId, id));
        if (current == null) {
            throw new ServiceException("延期申请不存在或无权访问");
        }
        return current;
    }

    private static Map<String, Object> snapshot(VisitorExtension e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", ValueFormats.id(e.getId()));
        map.put("companyId", ValueFormats.id(e.getCompanyId()));
        map.put("checkinId", ValueFormats.id(e.getCheckinId()));
        map.put("originalLeaveAt", ValueFormats.dateTime(e.getOriginalLeaveAt()));
        map.put("requestedLeaveAt", ValueFormats.dateTime(e.getRequestedLeaveAt()));
        map.put("extensionReason", e.getExtensionReason());
        map.put("requestedBy", ValueFormats.id(e.getRequestedBy()));
        map.put("confirmedBy", ValueFormats.id(e.getConfirmedBy()));
        map.put("confirmedAt", ValueFormats.dateTime(e.getConfirmedAt()));
        map.put("confirmResult", e.getConfirmResult());
        map.put("status", e.getStatus());
        map.put("versionNo", e.getVersionNo());
        return map;
    }

    private static ExtensionVO toVO(VisitorExtension e) {
        ExtensionVO vo = new ExtensionVO();
        vo.setId(ValueFormats.id(e.getId()));
        vo.setCompanyId(ValueFormats.id(e.getCompanyId()));
        vo.setCheckinId(ValueFormats.id(e.getCheckinId()));
        vo.setOriginalLeaveAt(ValueFormats.dateTime(e.getOriginalLeaveAt()));
        vo.setRequestedLeaveAt(ValueFormats.dateTime(e.getRequestedLeaveAt()));
        vo.setExtensionReason(e.getExtensionReason());
        vo.setRequestedBy(ValueFormats.id(e.getRequestedBy()));
        vo.setConfirmedBy(ValueFormats.id(e.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(e.getConfirmedAt()));
        vo.setConfirmResult(e.getConfirmResult());
        vo.setStatus(e.getStatus());
        vo.setCreatedAt(ValueFormats.dateTime(e.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(e.getUpdatedAt()));
        vo.setVersion(e.getVersionNo());
        return vo;
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }
}
