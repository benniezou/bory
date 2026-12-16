package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
import com.bory.gad.visitor.domain.VisitorBelonging;
import com.bory.gad.visitor.domain.VisitorBelongingEvent;
import com.bory.gad.visitor.domain.VisitorCheckin;
import com.bory.gad.visitor.dto.BelongingCheckRequest;
import com.bory.gad.visitor.dto.BelongingQuery;
import com.bory.gad.visitor.dto.BelongingRequest;
import com.bory.gad.visitor.mapper.VisitorBelongingEventMapper;
import com.bory.gad.visitor.mapper.VisitorBelongingMapper;
import com.bory.gad.visitor.mapper.VisitorCheckinMapper;
import com.bory.gad.visitor.service.VisitorBelongingService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.vo.BelongingEventVO;
import com.bory.gad.visitor.vo.BelongingVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 访客携带物品登记与出入核对（GAD-05 05.9）。
 *
 * <p>状态机：REGISTERED → APPROVED/REJECTED → EXITED（EXIT 且 MATCHED 时）。
 * 出入核对事件为追加式记录；物品登记编号由编码引擎发号（GAD-VB-XXXXXX）。
 */
@Service
public class VisitorBelongingServiceImpl implements VisitorBelongingService {

    private static final String BIZ = VisitorBelonging.NUMBER_BUSINESS_TYPE;

    private static final String IDEM_CREATE = "VISITOR_BELONGING_CREATE";

    private static final String LABEL = "携带物品";

    private static final int PAGE_MAX_SIZE = 200;

    private static final Set<String> BELONGING_TYPES = new HashSet<>(Arrays.asList(
            "EQUIPMENT", "TOOL", "GOODS", "PERSONAL", "OTHER"));

    private static final Set<String> CHECK_RESULTS = new HashSet<>(Arrays.asList(
            VisitorBelongingEvent.RESULT_MATCHED,
            VisitorBelongingEvent.RESULT_DIFFERENT,
            VisitorBelongingEvent.RESULT_EXCEPTION));

    private final VisitorBelongingMapper belongingMapper;

    private final VisitorBelongingEventMapper eventMapper;

    private final VisitorCheckinMapper checkinMapper;

    private final CompanyScopeResolver companyScopeResolver;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final VisitorAuditSupport visitorAuditSupport;

    public VisitorBelongingServiceImpl(VisitorBelongingMapper belongingMapper,
                                       VisitorBelongingEventMapper eventMapper,
                                       VisitorCheckinMapper checkinMapper,
                                       CompanyScopeResolver companyScopeResolver,
                                       IdempotencyGuard idempotencyGuard,
                                       BusinessNumberGenerator numberGenerator,
                                       AuditTrail auditTrail,
                                       VisitorAuditSupport visitorAuditSupport) {
        this.belongingMapper = belongingMapper;
        this.eventMapper = eventMapper;
        this.checkinMapper = checkinMapper;
        this.companyScopeResolver = companyScopeResolver;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.visitorAuditSupport = visitorAuditSupport;
    }

    // ------------------------------------------------------------ 读

    @Override
    public IPage<BelongingVO> page(BelongingQuery query) {
        Long companyId = query.getCompanyId();
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LambdaQueryWrapper<VisitorBelonging> wrapper = Wrappers.<VisitorBelonging>lambdaQuery()
                .eq(VisitorBelonging::getCompanyId, companyId)
                .eq(query.getCheckinId() != null, VisitorBelonging::getCheckinId, query.getCheckinId())
                .eq(StringUtils.hasText(query.getEntryStatus()), VisitorBelonging::getEntryStatus,
                        trim(query.getEntryStatus()))
                .eq(StringUtils.hasText(query.getBelongingType()), VisitorBelonging::getBelongingType,
                        trim(query.getBelongingType()));
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(VisitorBelonging::getBelongingNo, keyword)
                    .or().like(VisitorBelonging::getBelongingName, keyword)
                    .or().like(VisitorBelonging::getSerialNo, keyword));
        }
        wrapper.orderByDesc(VisitorBelonging::getCreatedAt).orderByDesc(VisitorBelonging::getId);
        IPage<VisitorBelonging> result = belongingMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Page<BelongingVO> out = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<BelongingVO> records = new ArrayList<>();
        for (VisitorBelonging row : result.getRecords()) {
            records.add(toVO(row, null));
        }
        out.setRecords(records);
        return out;
    }

    @Override
    public BelongingVO detail(Long companyId, Long id) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        VisitorBelonging current = require(companyId, id);
        List<VisitorBelongingEvent> events = eventMapper.selectList(Wrappers.<VisitorBelongingEvent>lambdaQuery()
                .eq(VisitorBelongingEvent::getCompanyId, companyId)
                .eq(VisitorBelongingEvent::getBelongingId, id)
                .orderByAsc(VisitorBelongingEvent::getEventAt)
                .orderByAsc(VisitorBelongingEvent::getId));
        List<BelongingEventVO> eventVos = new ArrayList<>();
        for (VisitorBelongingEvent event : events) {
            eventVos.add(toEventVO(event));
        }
        return toVO(current, eventVos);
    }

    // ------------------------------------------------------------ 写

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(BelongingRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long checkinId = ValueFormats.requireId(request.getCheckinId(), "到访登记");
        String belongingType = ValueFormats.requireText(request.getBelongingType(), "物品类型", 32);
        if (!BELONGING_TYPES.contains(belongingType)) {
            throw new ServiceException("物品类型不合法");
        }
        String belongingName = ValueFormats.requireText(request.getBelongingName(), "物品名称", 255);
        String specification = ValueFormats.trimToNull(request.getSpecification(), 500, "规格型号");
        String serialNo = ValueFormats.trimToNull(request.getSerialNo(), 128, "序列号");
        BigDecimal quantity = parseQuantity(request.getQuantity(), "数量");
        String unitCode = ValueFormats.trimToNull(request.getUnitCode(), 32, "单位");
        String remark = ValueFormats.trimToNull(request.getRemark(), 1000, "备注");

        String key = idempotencyGuard.requireKey(idempotencyKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(
                str(companyId), str(checkinId), belongingName, serialNo == null ? "" : serialNo));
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
        assertCheckinOnSite(checkin, "当前到访状态不允许登记物品");

        LocalDateTime now = LocalDateTime.now();
        VisitorBelonging entity = new VisitorBelonging();
        entity.setCompanyId(companyId);
        entity.setCheckinId(checkinId);
        entity.setBelongingNo(numberGenerator.next(BIZ, null));
        entity.setBelongingType(belongingType);
        entity.setBelongingName(belongingName);
        entity.setSpecification(specification);
        entity.setSerialNo(serialNo);
        entity.setQuantity(quantity);
        entity.setUnitCode(unitCode);
        entity.setEntryStatus(VisitorBelonging.STATUS_REGISTERED);
        entity.setExitChecked(0);
        entity.setRemark(remark);
        entity.setCreatedBy(operator.getOperatorId());
        entity.setCreatedAt(now);
        entity.setUpdatedBy(operator.getOperatorId());
        entity.setUpdatedAt(now);
        entity.setVersionNo(1);
        entity.setDelFlag("0");
        belongingMapper.insert(entity);
        visitorAuditSupport.logBusiness(companyId, BIZ, entity.getId(), "CREATE", null,
                snapshot(entity), null, operator);
        idempotencyGuard.record(IDEM_CREATE, key, fingerprint, entity.getId(), companyId,
                operator.getOperatorId());
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long companyId, Long id, Integer version, String result, String remark) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String approvalResult = ValueFormats.requireText(result, "确认结果", 20);
        if (!VisitorBelonging.RESULT_APPROVED.equals(approvalResult)
                && !VisitorBelonging.RESULT_REJECTED.equals(approvalResult)) {
            throw new ServiceException("确认结果只能为 APPROVED 或 REJECTED");
        }
        String approvalRemark = ValueFormats.trimToNull(remark, 1000, "确认意见");
        VisitorBelonging current = require(companyId, id);
        if (!VisitorBelonging.STATUS_REGISTERED.equals(current.getEntryStatus())) {
            throw new ServiceException("当前状态不允许确认物品放行");
        }
        OptimisticLockUtils.requireVersion(version, LABEL);
        if (!version.equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = belongingMapper.update(null, Wrappers.<VisitorBelonging>lambdaUpdate()
                .eq(VisitorBelonging::getCompanyId, companyId)
                .eq(VisitorBelonging::getId, id)
                .eq(VisitorBelonging::getVersionNo, version)
                .eq(VisitorBelonging::getEntryStatus, VisitorBelonging.STATUS_REGISTERED)
                .set(VisitorBelonging::getEntryStatus, approvalResult)
                .set(VisitorBelonging::getApprovalResult, approvalResult)
                .set(VisitorBelonging::getApprovedBy, operator.getOperatorId())
                .set(VisitorBelonging::getApprovedAt, now)
                .set(VisitorBelonging::getUpdatedBy, operator.getOperatorId())
                .set(VisitorBelonging::getUpdatedAt, now)
                .setSql("version_no = version_no + 1"));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        String action = VisitorBelonging.RESULT_APPROVED.equals(approvalResult) ? "APPROVE" : "REJECT";
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, current.getEntryStatus(),
                approvalResult, action, operator, approvalRemark);
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "UPDATE", snapshot(current),
                snapshot(require(companyId, id)), approvalRemark, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void check(Long id, BelongingCheckRequest request) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long belongingId = ValueFormats.requireId(id, "携带物品");
        VisitorBelonging current = require(companyId, belongingId);
        if (!VisitorBelonging.STATUS_APPROVED.equals(current.getEntryStatus())) {
            throw new ServiceException("当前状态不允许核对物品");
        }
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        if (!request.getVersion().equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        String eventType = ValueFormats.requireText(request.getEventType(), "核对类型", 16);
        if (!VisitorBelongingEvent.EVENT_ENTRY.equals(eventType)
                && !VisitorBelongingEvent.EVENT_EXIT.equals(eventType)) {
            throw new ServiceException("物品核对类型只能为 ENTRY 或 EXIT");
        }
        BigDecimal quantity = parseQuantity(request.getQuantity(), "核对数量");
        String checkResult = ValueFormats.requireText(request.getCheckResult(), "核对结果", 20);
        if (!CHECK_RESULTS.contains(checkResult)) {
            throw new ServiceException("核对结果只能为 MATCHED、DIFFERENT 或 EXCEPTION");
        }
        String differenceNote = ValueFormats.trimToNull(request.getDifferenceNote(), 1000, "差异说明");

        LocalDateTime now = LocalDateTime.now();
        VisitorBelongingEvent event = new VisitorBelongingEvent();
        event.setCompanyId(companyId);
        event.setBelongingId(belongingId);
        event.setEventType(eventType);
        event.setEventAt(now);
        event.setQuantity(quantity);
        event.setCheckedBy(operator.getOperatorId());
        event.setCheckResult(checkResult);
        event.setDifferenceNote(differenceNote);
        event.setCreatedAt(now);
        eventMapper.insert(event);

        LambdaUpdateWrapper<VisitorBelonging> wrapper = Wrappers.<VisitorBelonging>lambdaUpdate()
                .eq(VisitorBelonging::getCompanyId, companyId)
                .eq(VisitorBelonging::getId, belongingId)
                .eq(VisitorBelonging::getVersionNo, request.getVersion())
                .set(VisitorBelonging::getUpdatedBy, operator.getOperatorId())
                .set(VisitorBelonging::getUpdatedAt, now)
                .setSql("version_no = version_no + 1");
        if (VisitorBelongingEvent.EVENT_EXIT.equals(eventType)) {
            if (VisitorBelongingEvent.RESULT_MATCHED.equals(checkResult)) {
                wrapper.set(VisitorBelonging::getEntryStatus, VisitorBelonging.STATUS_EXITED);
            }
            wrapper.set(VisitorBelonging::getExitChecked, 1)
                    .set(VisitorBelonging::getExitCheckedBy, operator.getOperatorId())
                    .set(VisitorBelonging::getExitCheckedAt, now);
        }
        int rows = belongingMapper.update(null, wrapper);
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        visitorAuditSupport.logBusiness(companyId, BIZ, belongingId, "UPDATE", snapshot(current),
                snapshot(require(companyId, belongingId)), null, operator);
    }

    // ------------------------------------------------------------ 内部

    private VisitorBelonging require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或携带物品ID");
        }
        VisitorBelonging current = belongingMapper.selectOne(Wrappers.<VisitorBelonging>lambdaQuery()
                .eq(VisitorBelonging::getCompanyId, companyId)
                .eq(VisitorBelonging::getId, id));
        if (current == null) {
            throw new ServiceException("携带物品不存在或无权访问");
        }
        return current;
    }

    private static void assertCheckinOnSite(VisitorCheckin checkin, String message) {
        if (!VisitorCheckin.STATUS_CHECKED_IN.equals(checkin.getStatus())
                && !VisitorCheckin.STATUS_IN_SITE.equals(checkin.getStatus())) {
            throw new ServiceException(message);
        }
    }

    private static BigDecimal parseQuantity(String raw, String fieldName) {
        if (raw == null || raw.trim().isEmpty()) {
            return BigDecimal.ONE;
        }
        BigDecimal value;
        try {
            value = new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            throw new ServiceException("数量格式不正确");
        }
        return ValueFormats.requirePositive(value, fieldName);
    }

    private static Map<String, Object> snapshot(VisitorBelonging e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", ValueFormats.id(e.getId()));
        map.put("companyId", ValueFormats.id(e.getCompanyId()));
        map.put("checkinId", ValueFormats.id(e.getCheckinId()));
        map.put("belongingNo", e.getBelongingNo());
        map.put("belongingType", e.getBelongingType());
        map.put("belongingName", e.getBelongingName());
        map.put("specification", e.getSpecification());
        map.put("serialNo", e.getSerialNo());
        map.put("quantity", ValueFormats.decimal(e.getQuantity()));
        map.put("unitCode", e.getUnitCode());
        map.put("entryStatus", e.getEntryStatus());
        map.put("approvalResult", e.getApprovalResult());
        map.put("approvedBy", ValueFormats.id(e.getApprovedBy()));
        map.put("approvedAt", ValueFormats.dateTime(e.getApprovedAt()));
        map.put("exitChecked", e.getExitChecked());
        map.put("exitCheckedBy", ValueFormats.id(e.getExitCheckedBy()));
        map.put("exitCheckedAt", ValueFormats.dateTime(e.getExitCheckedAt()));
        map.put("remark", e.getRemark());
        map.put("versionNo", e.getVersionNo());
        return map;
    }

    private static BelongingVO toVO(VisitorBelonging e, List<BelongingEventVO> events) {
        BelongingVO vo = new BelongingVO();
        vo.setId(ValueFormats.id(e.getId()));
        vo.setCompanyId(ValueFormats.id(e.getCompanyId()));
        vo.setCheckinId(ValueFormats.id(e.getCheckinId()));
        vo.setBelongingNo(e.getBelongingNo());
        vo.setBelongingType(e.getBelongingType());
        vo.setBelongingName(e.getBelongingName());
        vo.setSpecification(e.getSpecification());
        vo.setSerialNo(e.getSerialNo());
        vo.setQuantity(ValueFormats.decimal(e.getQuantity()));
        vo.setUnitCode(e.getUnitCode());
        vo.setEntryStatus(e.getEntryStatus());
        vo.setApprovalResult(e.getApprovalResult());
        vo.setApprovedBy(ValueFormats.id(e.getApprovedBy()));
        vo.setApprovedAt(ValueFormats.dateTime(e.getApprovedAt()));
        vo.setExitChecked(e.getExitChecked() != null && e.getExitChecked() == 1);
        vo.setExitCheckedBy(ValueFormats.id(e.getExitCheckedBy()));
        vo.setExitCheckedAt(ValueFormats.dateTime(e.getExitCheckedAt()));
        vo.setRemark(e.getRemark());
        vo.setCreatedBy(ValueFormats.id(e.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(e.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(e.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(e.getUpdatedAt()));
        vo.setVersion(e.getVersionNo());
        vo.setEvents(events);
        return vo;
    }

    private static BelongingEventVO toEventVO(VisitorBelongingEvent e) {
        BelongingEventVO vo = new BelongingEventVO();
        vo.setId(ValueFormats.id(e.getId()));
        vo.setBelongingId(ValueFormats.id(e.getBelongingId()));
        vo.setEventType(e.getEventType());
        vo.setEventAt(ValueFormats.dateTime(e.getEventAt()));
        vo.setQuantity(ValueFormats.decimal(e.getQuantity()));
        vo.setCheckedBy(ValueFormats.id(e.getCheckedBy()));
        vo.setCheckResult(e.getCheckResult());
        vo.setDifferenceNote(e.getDifferenceNote());
        return vo;
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }
}
