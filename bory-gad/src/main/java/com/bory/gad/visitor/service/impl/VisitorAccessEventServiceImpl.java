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
import com.bory.gad.visitor.domain.VisitorAccessEvent;
import com.bory.gad.visitor.domain.VisitorCheckin;
import com.bory.gad.visitor.domain.VisitorPass;
import com.bory.gad.visitor.domain.VisitorPassLocation;
import com.bory.gad.visitor.dto.VisitorAccessEventQuery;
import com.bory.gad.visitor.dto.VisitorAccessEventReportRequest;
import com.bory.gad.visitor.mapper.VisitorAccessEventMapper;
import com.bory.gad.visitor.mapper.VisitorCheckinMapper;
import com.bory.gad.visitor.mapper.VisitorPassLocationMapper;
import com.bory.gad.visitor.mapper.VisitorPassMapper;
import com.bory.gad.visitor.service.VisitorAccessEventService;
import com.bory.gad.visitor.service.VisitorCheckoutService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorDateTimes;
import com.bory.gad.visitor.vo.VisitorAccessEventVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 05.7 通行事件：上报判定（通行证有效性 / 地点授权）与联动（入厂 / 出口自动离厂）。
 */
@Service
public class VisitorAccessEventServiceImpl implements VisitorAccessEventService {

    private static final int PAGE_MAX_SIZE = 200;

    private static final String BIZ_TYPE = "VISITOR_ACCESS_EVENT";

    private static final String BIZ_CREATE = VisitorAccessEvent.NUMBER_BUSINESS_TYPE;

    private final VisitorAccessEventMapper eventMapper;

    private final VisitorPassMapper passMapper;

    private final VisitorPassLocationMapper locationMapper;

    private final VisitorCheckinMapper checkinMapper;

    private final VisitorCheckoutService visitorCheckoutService;

    private final VisitorAuditSupport auditSupport;

    private final BusinessNumberGenerator numberGenerator;

    private final CompanyScopeResolver companyScopeResolver;

    private final IdempotencyGuard idempotencyGuard;

    public VisitorAccessEventServiceImpl(VisitorAccessEventMapper eventMapper,
                                         VisitorPassMapper passMapper,
                                         VisitorPassLocationMapper locationMapper,
                                         VisitorCheckinMapper checkinMapper,
                                         VisitorCheckoutService visitorCheckoutService,
                                         VisitorAuditSupport auditSupport,
                                         BusinessNumberGenerator numberGenerator,
                                         CompanyScopeResolver companyScopeResolver,
                                         IdempotencyGuard idempotencyGuard) {
        this.eventMapper = eventMapper;
        this.passMapper = passMapper;
        this.locationMapper = locationMapper;
        this.checkinMapper = checkinMapper;
        this.visitorCheckoutService = visitorCheckoutService;
        this.auditSupport = auditSupport;
        this.numberGenerator = numberGenerator;
        this.companyScopeResolver = companyScopeResolver;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VisitorAccessEventVO> page(VisitorAccessEventQuery query) {
        Long companyId = query.getCompanyId();
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();

        LambdaQueryWrapper<VisitorAccessEvent> wrapper = Wrappers.<VisitorAccessEvent>lambdaQuery()
                .eq(VisitorAccessEvent::getCompanyId, companyId)
                .eq(query.getCheckinId() != null, VisitorAccessEvent::getCheckinId, query.getCheckinId())
                .eq(query.getPassId() != null, VisitorAccessEvent::getPassId, query.getPassId())
                .eq(query.getLocationId() != null, VisitorAccessEvent::getLocationId, query.getLocationId())
                .eq(StringUtils.hasText(query.getDirection()), VisitorAccessEvent::getDirection,
                        trim(query.getDirection()))
                .eq(StringUtils.hasText(query.getAccessResult()), VisitorAccessEvent::getAccessResult,
                        trim(query.getAccessResult()));
        if (StringUtils.hasText(query.getDateFrom())) {
            LocalDateTime from = VisitorDateTimes.parse(query.getDateFrom(), "开始时间");
            wrapper.ge(VisitorAccessEvent::getEventAt, from);
        }
        if (StringUtils.hasText(query.getDateTo())) {
            LocalDateTime to = VisitorDateTimes.parse(query.getDateTo(), "结束时间");
            if (trim(query.getDateTo()).length() <= 10) {
                wrapper.lt(VisitorAccessEvent::getEventAt, to.plusDays(1));
            } else {
                wrapper.le(VisitorAccessEvent::getEventAt, to);
            }
        }
        wrapper.orderByDesc(VisitorAccessEvent::getEventAt).orderByDesc(VisitorAccessEvent::getId);
        IPage<VisitorAccessEvent> source = eventMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return source.convert(this::toVO);
    }

    // ------------------------------------------------------------ 上报

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long report(VisitorAccessEventReportRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);

        String key = idempotencyGuard.requireKey(idempotencyKey);
        String deviceEventId = ValueFormats.trimToNull(request.getDeviceEventId(), 128, "设备事件ID");
        String requestCardNo = ValueFormats.trimToNull(request.getPassCardNo(), 64, "通行卡号");
        String directionRaw = trim(request.getDirection());
        String fingerprint = RequestFingerprint.of(Arrays.asList(
                str(companyId), str(deviceEventId), str(requestCardNo), str(directionRaw),
                str(request.getLocationId()), str(request.getEventAt())));
        Long replay = idempotencyGuard.findReplayResult(BIZ_CREATE, key, fingerprint);
        if (replay != null) {
            return replay;
        }

        Long locationId = ValueFormats.requireId(request.getLocationId(), "通行地点");
        if (!VisitorAccessEvent.DIRECTION_IN.equals(directionRaw)
                && !VisitorAccessEvent.DIRECTION_OUT.equals(directionRaw)) {
            throw new ServiceException("通行方向不合法（IN/OUT）");
        }
        String direction = directionRaw;
        LocalDateTime eventAt = VisitorDateTimes.orNow(request.getEventAt(), "通行时间");
        String eventSource = StringUtils.hasText(request.getEventSource())
                ? ValueFormats.requireText(request.getEventSource(), "事件来源", 24)
                : VisitorAccessEvent.SOURCE_MANUAL;
        String gateName = ValueFormats.trimToNull(request.getGateName(), 128, "门岗名称");

        if (deviceEventId != null) {
            VisitorAccessEvent existingDevice = findDeviceEvent(companyId, deviceEventId);
            if (existingDevice != null) {
                idempotencyGuard.record(BIZ_CREATE, key, fingerprint, existingDevice.getId(),
                        companyId, operator.getOperatorId());
                return existingDevice.getId();
            }
        }

        VisitorPass pass = resolvePass(companyId, request, requestCardNo);

        boolean allowed = false;
        String denyReason = null;
        if (pass == null) {
            denyReason = "未找到有效通行证";
        } else if (!VisitorPass.STATUS_ACTIVE.equals(pass.getPassStatus())) {
            denyReason = "通行证已失效（" + pass.getPassStatus() + "）";
        } else if (pass.getValidFrom() != null && eventAt.isBefore(pass.getValidFrom())) {
            denyReason = "通行证尚未生效";
        } else if (pass.getValidTo() != null && eventAt.isAfter(pass.getValidTo())) {
            denyReason = "通行证已过期";
        } else {
            List<VisitorPassLocation> locations = locationMapper.selectList(
                    Wrappers.<VisitorPassLocation>lambdaQuery()
                            .eq(VisitorPassLocation::getCompanyId, companyId)
                            .eq(VisitorPassLocation::getPassId, pass.getId()));
            if (locations.isEmpty()) {
                allowed = true;
            } else {
                boolean denied = false;
                for (VisitorPassLocation location : locations) {
                    if (locationId.equals(location.getLocationId())
                            && VisitorPassLocation.ACCESS_DENY.equals(location.getAccessType())) {
                        denied = true;
                        break;
                    }
                }
                if (denied) {
                    denyReason = "该地点禁止通行";
                } else {
                    for (VisitorPassLocation location : locations) {
                        if (!locationId.equals(location.getLocationId())
                                || !VisitorPassLocation.ACCESS_ALLOW.equals(location.getAccessType())) {
                            continue;
                        }
                        if (location.getValidFrom() != null && eventAt.isBefore(location.getValidFrom())) {
                            continue;
                        }
                        if (location.getValidTo() != null && eventAt.isAfter(location.getValidTo())) {
                            continue;
                        }
                        allowed = true;
                        break;
                    }
                    if (!allowed) {
                        denyReason = "通行地点不在授权范围";
                    }
                }
            }
        }

        Long checkinId = pass != null && pass.getCheckinId() != null ? pass.getCheckinId() : request.getCheckinId();
        Long visitorId = pass != null ? pass.getVisitorId() : null;
        String passCardNo = pass != null ? pass.getPassCardNo() : requestCardNo;
        LocalDateTime now = LocalDateTime.now();

        VisitorAccessEvent event = new VisitorAccessEvent();
        event.setCompanyId(companyId);
        event.setEventNo(numberGenerator.next(BIZ_CREATE, null));
        event.setCheckinId(checkinId);
        event.setPassId(pass != null ? pass.getId() : null);
        event.setVisitorId(visitorId);
        event.setPassCardNo(passCardNo);
        event.setLocationId(locationId);
        event.setGateName(gateName);
        event.setDirection(direction);
        event.setEventAt(eventAt);
        event.setEventSource(eventSource);
        event.setAccessResult(allowed ? VisitorAccessEvent.RESULT_ALLOWED : VisitorAccessEvent.RESULT_DENIED);
        event.setDenyReason(denyReason);
        event.setDeviceEventId(deviceEventId);
        event.setOperatorId(operator.getOperatorId());
        event.setRawEventSnapshot(trimToNullRaw(request.getRawEventSnapshot()));
        event.setCreatedAt(now);
        try {
            eventMapper.insert(event);
        } catch (DuplicateKeyException ex) {
            if (deviceEventId != null) {
                VisitorAccessEvent existing = findDeviceEvent(companyId, deviceEventId);
                if (existing != null) {
                    idempotencyGuard.record(BIZ_CREATE, key, fingerprint, existing.getId(),
                            companyId, operator.getOperatorId());
                    return existing.getId();
                }
            }
            throw new ServiceException("通行事件重复上报，请重试");
        }

        if (allowed) {
            if (VisitorAccessEvent.DIRECTION_IN.equals(direction) && checkinId != null) {
                checkinMapper.update(null, Wrappers.<VisitorCheckin>lambdaUpdate()
                        .eq(VisitorCheckin::getCompanyId, companyId)
                        .eq(VisitorCheckin::getId, checkinId)
                        .eq(VisitorCheckin::getStatus, VisitorCheckin.STATUS_CHECKED_IN)
                        .set(VisitorCheckin::getStatus, VisitorCheckin.STATUS_IN_SITE)
                        .set(VisitorCheckin::getUpdatedBy, operator.getOperatorId())
                        .set(VisitorCheckin::getUpdatedAt, now));
            } else if (VisitorAccessEvent.DIRECTION_OUT.equals(direction) && checkinId != null) {
                visitorCheckoutService.autoCheckoutByExit(companyId, checkinId, locationId, eventAt, operator);
            }
        }

        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("eventNo", event.getEventNo());
        snapshot.put("passId", event.getPassId());
        snapshot.put("checkinId", checkinId);
        snapshot.put("locationId", locationId);
        snapshot.put("direction", direction);
        snapshot.put("eventAt", VisitorDateTimes.format(eventAt));
        snapshot.put("accessResult", event.getAccessResult());
        snapshot.put("denyReason", denyReason);
        auditSupport.logBusiness(companyId, BIZ_TYPE, event.getId(), "CREATE", null, snapshot,
                "通行事件上报", operator);

        idempotencyGuard.record(BIZ_CREATE, key, fingerprint, event.getId(), companyId, operator.getOperatorId());
        return event.getId();
    }

    // ------------------------------------------------------------ 内部

    private VisitorAccessEvent findDeviceEvent(Long companyId, String deviceEventId) {
        return eventMapper.selectOne(Wrappers.<VisitorAccessEvent>lambdaQuery()
                .eq(VisitorAccessEvent::getCompanyId, companyId)
                .eq(VisitorAccessEvent::getDeviceEventId, deviceEventId)
                .last("LIMIT 1"));
    }

    private VisitorPass resolvePass(Long companyId, VisitorAccessEventReportRequest request, String passCardNo) {
        if (request.getPassId() != null) {
            VisitorPass pass = passMapper.selectOne(Wrappers.<VisitorPass>lambdaQuery()
                    .eq(VisitorPass::getCompanyId, companyId)
                    .eq(VisitorPass::getId, request.getPassId())
                    .last("LIMIT 1"));
            if (pass == null) {
                throw new ServiceException("通行证不存在");
            }
            return pass;
        }
        if (passCardNo != null) {
            return passMapper.selectOne(Wrappers.<VisitorPass>lambdaQuery()
                    .eq(VisitorPass::getCompanyId, companyId)
                    .eq(VisitorPass::getPassCardNo, passCardNo)
                    .last("LIMIT 1"));
        }
        if (request.getCheckinId() != null) {
            return passMapper.selectOne(Wrappers.<VisitorPass>lambdaQuery()
                    .eq(VisitorPass::getCompanyId, companyId)
                    .eq(VisitorPass::getCheckinId, request.getCheckinId())
                    .eq(VisitorPass::getPassStatus, VisitorPass.STATUS_ACTIVE)
                    .orderByDesc(VisitorPass::getIssueAt)
                    .last("LIMIT 1"));
        }
        return null;
    }

    private VisitorAccessEventVO toVO(VisitorAccessEvent event) {
        VisitorAccessEventVO vo = new VisitorAccessEventVO();
        vo.setId(ValueFormats.id(event.getId()));
        vo.setCompanyId(ValueFormats.id(event.getCompanyId()));
        vo.setEventNo(event.getEventNo());
        vo.setCheckinId(ValueFormats.id(event.getCheckinId()));
        vo.setPassId(ValueFormats.id(event.getPassId()));
        vo.setVisitorId(ValueFormats.id(event.getVisitorId()));
        vo.setPassCardNo(event.getPassCardNo());
        vo.setLocationId(ValueFormats.id(event.getLocationId()));
        vo.setGateName(event.getGateName());
        vo.setDirection(event.getDirection());
        vo.setEventAt(ValueFormats.dateTime(event.getEventAt()));
        vo.setEventSource(event.getEventSource());
        vo.setAccessResult(event.getAccessResult());
        vo.setDenyReason(event.getDenyReason());
        vo.setDeviceEventId(event.getDeviceEventId());
        vo.setOperatorId(ValueFormats.id(event.getOperatorId()));
        vo.setRawEventSnapshot(event.getRawEventSnapshot());
        vo.setCreatedAt(ValueFormats.dateTime(event.getCreatedAt()));
        return vo;
    }

    private static String trimToNullRaw(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
