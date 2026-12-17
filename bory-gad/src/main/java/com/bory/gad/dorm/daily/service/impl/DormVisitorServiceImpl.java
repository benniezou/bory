package com.bory.gad.dorm.daily.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.daily.constants.DormDailyConstants;
import com.bory.gad.dorm.daily.domain.DormVisitor;
import com.bory.gad.dorm.daily.dto.DormVisitorActionRequest;
import com.bory.gad.dorm.daily.dto.DormVisitorArriveRequest;
import com.bory.gad.dorm.daily.dto.DormVisitorLeaveRequest;
import com.bory.gad.dorm.daily.dto.DormVisitorQuery;
import com.bory.gad.dorm.daily.dto.DormVisitorUpsertRequest;
import com.bory.gad.dorm.daily.mapper.DormVisitorMapper;
import com.bory.gad.dorm.daily.service.IDormVisitorService;
import com.bory.gad.dorm.daily.vo.DormVisitorVO;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 宿舍访客登记编排。
 *
 * <p>状态机：REGISTERED→CONFIRMED→ARRIVED→LEFT；
 * REGISTERED/CONFIRMED 可拒绝或取消；LEFT/REJECTED/CANCELLED 为终态。
 * 仅 REGISTERED 可编辑基础信息；被访员工须存在同公司 CHECKED_IN 在住分配且楼栋/房间一致；
 * 确认人不得为登记人或被访员工。
 */
@Service
public class DormVisitorServiceImpl implements IDormVisitorService {

    private static final String BIZ = DormDailyConstants.BIZ_VISITOR;

    private final DormVisitorTxService txService;

    private final DormVisitorMapper visitorMapper;

    private final DormBuildingMapper buildingMapper;

    private final DormRoomMapper roomMapper;

    private final DormAllocationMapper allocationMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormVisitorServiceImpl(DormVisitorTxService txService,
                                  DormVisitorMapper visitorMapper,
                                  DormBuildingMapper buildingMapper,
                                  DormRoomMapper roomMapper,
                                  DormAllocationMapper allocationMapper,
                                  IdempotencyGuard idempotencyGuard,
                                  CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.visitorMapper = visitorMapper;
        this.buildingMapper = buildingMapper;
        this.roomMapper = roomMapper;
        this.allocationMapper = allocationMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormVisitorVO> page(DormVisitorQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormDailySupport.requireCompany(query.getCompanyId());
        long pageNum = DormDailySupport.pageNum(query.getPageNum());
        long pageSize = DormDailySupport.pageSize(query.getPageSize());
        Page<DormVisitor> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormVisitor>lambdaQuery()
                .eq(DormVisitor::getCompanyId, companyId)
                .eq(query.getResidentEmployeeId() != null, DormVisitor::getResidentEmployeeId,
                        query.getResidentEmployeeId())
                .eq(query.getBuildingId() != null, DormVisitor::getBuildingId, query.getBuildingId())
                .eq(query.getRoomId() != null, DormVisitor::getRoomId, query.getRoomId())
                .eq(query.getRecordedBy() != null, DormVisitor::getRecordedBy, query.getRecordedBy())
                .eq(StringUtils.hasText(query.getStatus()), DormVisitor::getStatus,
                        DormDailySupport.normalizeOptionalOrNull(query.getStatus(),
                                DormDailyConstants.VISITOR_STATUSES, "访客登记状态"))
                .ge(query.getExpectedArrivalFrom() != null, DormVisitor::getExpectedArrivalAt,
                        query.getExpectedArrivalFrom())
                .le(query.getExpectedArrivalTo() != null, DormVisitor::getExpectedArrivalAt,
                        query.getExpectedArrivalTo())
                .ge(query.getActualArrivalFrom() != null, DormVisitor::getActualArrivalAt,
                        query.getActualArrivalFrom())
                .le(query.getActualArrivalTo() != null, DormVisitor::getActualArrivalAt,
                        query.getActualArrivalTo());
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormVisitor::getVisitorRecordNo, keyword)
                    .or().like(DormVisitor::getVisitorName, keyword));
        }
        wrapper.orderByDesc(DormVisitor::getCreatedAt).orderByDesc(DormVisitor::getId);
        IPage<DormVisitor> source = visitorMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormVisitorVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormVisitor> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormVisitorVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormDailySupport.requireCompany(companyId);
        Long visitorId = ValueFormats.requireId(id, "访客登记ID");
        return toVO(requireAccessible(resolvedCompanyId, visitorId));
    }

    @Override
    public String create(DormVisitorUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormDailySupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        DormDailySupport.rejectManualNumber(request.getVisitorRecordNo(), "访客登记编号");
        Fields fields = normalizeFields(request);
        Long recordedBy = DormDailySupport.resolveOperatorActor(request.getRecordedBy(),
                operator.getOperatorId(), "登记人");
        String reason = DormDailySupport.reasonOrDefault(request.getReason(),
                DormDailyConstants.DEFAULT_VISITOR_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormDailyConstants.ACTION_CREATE, companyId, null, fields,
                recordedBy, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        validateAccommodation(companyId, fields.residentEmployeeId, fields.buildingId, fields.roomId);

        DormVisitor visitor = new DormVisitor();
        visitor.setCompanyId(companyId);
        applyFields(visitor, fields);
        visitor.setResidentEmployeeId(fields.residentEmployeeId);
        visitor.setBuildingId(fields.buildingId);
        visitor.setRoomId(fields.roomId);
        visitor.setRecordedBy(recordedBy);
        Long id = txService.create(visitor, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    @Override
    public void update(Long id, DormVisitorUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormDailySupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long visitorId = ValueFormats.requireId(id, "访客登记ID");
        DormDailySupport.rejectManualNumber(request.getVisitorRecordNo(), "访客登记编号");
        Fields fields = normalizeFields(request);
        String reason = DormDailySupport.reasonOrDefault(request.getReason(),
                DormDailyConstants.DEFAULT_VISITOR_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormDailyConstants.ACTION_UPDATE, companyId, visitorId, fields,
                null, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormVisitor current = requireAccessible(companyId, visitorId);
        if (!DormDailyConstants.isVisitorEditable(current.getStatus())) {
            throw new ServiceException("仅已登记(REGISTERED)状态的访客登记可修改");
        }
        if (request.getRecordedBy() != null) {
            DormDailySupport.checkOptionalId(request.getRecordedBy(), "登记人");
            if (!request.getRecordedBy().equals(current.getRecordedBy())) {
                throw new ServiceException("登记人不允许修改");
            }
        }
        if (!fields.residentEmployeeId.equals(current.getResidentEmployeeId())
                || !fields.buildingId.equals(current.getBuildingId())
                || !fields.roomId.equals(current.getRoomId())) {
            throw new ServiceException("被访员工、楼栋、房间不允许修改");
        }
        validateAccommodation(companyId, current.getResidentEmployeeId(), current.getBuildingId(),
                current.getRoomId());
        DormVisitor patch = copyVisitor(current);
        applyFields(patch, fields);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, DormVisitorActionRequest request, String rawKey) {
        DormVisitorActionRequest req = request == null ? new DormVisitorActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormDailySupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long visitorId = ValueFormats.requireId(id, "访客登记ID");
        String reason = DormDailySupport.reasonOrDefault(req.getReason(),
                DormDailyConstants.DEFAULT_VISITOR_CONFIRM_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormDailyConstants.ACTION_CONFIRM,
                DormDailySupport.str(resolvedCompanyId), DormDailySupport.str(visitorId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormVisitor current = requireAccessible(resolvedCompanyId, visitorId);
        if (DormDailyConstants.VISITOR_STATUS_CONFIRMED.equals(current.getStatus())) {
            throw new ServiceException("访客登记已确认，不允许重复确认");
        }
        if (!DormDailyConstants.VISITOR_STATUS_REGISTERED.equals(current.getStatus())) {
            throw new ServiceException("仅已登记(REGISTERED)状态的访客登记可确认");
        }
        Long operatorId = operator.getOperatorId();
        if (operatorId.equals(current.getRecordedBy())) {
            throw new ServiceException("确认人不得为登记人");
        }
        if (operatorId.equals(current.getResidentEmployeeId())) {
            throw new ServiceException("确认人不得为被访员工");
        }
        DormVisitor patch = copyVisitor(current);
        patch.setConfirmedBy(operatorId);
        patch.setConfirmedAt(LocalDateTime.now());
        txService.confirm(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyId, Long id, DormVisitorActionRequest request, String rawKey) {
        DormVisitorActionRequest req = request == null ? new DormVisitorActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormDailySupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long visitorId = ValueFormats.requireId(id, "访客登记ID");
        String reason = DormDailySupport.reasonOrDefault(req.getReason(),
                DormDailyConstants.DEFAULT_VISITOR_REJECT_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormDailyConstants.ACTION_REJECT,
                DormDailySupport.str(resolvedCompanyId), DormDailySupport.str(visitorId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormVisitor current = requireAccessible(resolvedCompanyId, visitorId);
        if (DormDailyConstants.VISITOR_STATUS_REJECTED.equals(current.getStatus())) {
            throw new ServiceException("访客登记已拒绝，不允许重复拒绝");
        }
        if (!DormDailyConstants.canTransitVisitor(current.getStatus(),
                DormDailyConstants.VISITOR_STATUS_REJECTED)) {
            throw new ServiceException("当前状态不允许拒绝访客登记");
        }
        txService.reject(current, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, DormVisitorActionRequest request, String rawKey) {
        DormVisitorActionRequest req = request == null ? new DormVisitorActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormDailySupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long visitorId = ValueFormats.requireId(id, "访客登记ID");
        String reason = DormDailySupport.reasonOrDefault(req.getReason(),
                DormDailyConstants.DEFAULT_VISITOR_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormDailyConstants.ACTION_CANCEL,
                DormDailySupport.str(resolvedCompanyId), DormDailySupport.str(visitorId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormVisitor current = requireAccessible(resolvedCompanyId, visitorId);
        if (DormDailyConstants.VISITOR_STATUS_CANCELLED.equals(current.getStatus())) {
            throw new ServiceException("访客登记已取消，不允许重复取消");
        }
        if (!DormDailyConstants.canTransitVisitor(current.getStatus(),
                DormDailyConstants.VISITOR_STATUS_CANCELLED)) {
            throw new ServiceException("当前状态不允许取消访客登记");
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    @Override
    public void arrive(Long companyId, Long id, DormVisitorArriveRequest request, String rawKey) {
        DormVisitorArriveRequest req = request == null ? new DormVisitorArriveRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormDailySupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long visitorId = ValueFormats.requireId(id, "访客登记ID");
        LocalDateTime actualArrivalAt = req.getActualArrivalAt() == null
                ? LocalDateTime.now() : req.getActualArrivalAt();
        String reason = DormDailySupport.reasonOrDefault(req.getReason(),
                DormDailyConstants.DEFAULT_VISITOR_ARRIVE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormDailyConstants.ACTION_ARRIVE,
                DormDailySupport.str(resolvedCompanyId), DormDailySupport.str(visitorId),
                DormDailySupport.dateTime(actualArrivalAt), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormVisitor current = requireAccessible(resolvedCompanyId, visitorId);
        if (DormDailyConstants.VISITOR_STATUS_ARRIVED.equals(current.getStatus())) {
            throw new ServiceException("访客已到达，不允许重复登记到达");
        }
        if (!DormDailyConstants.VISITOR_STATUS_CONFIRMED.equals(current.getStatus())) {
            throw new ServiceException("仅已确认(CONFIRMED)状态的访客登记可登记到达");
        }
        DormVisitor patch = copyVisitor(current);
        patch.setActualArrivalAt(actualArrivalAt);
        txService.arrive(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void leave(Long companyId, Long id, DormVisitorLeaveRequest request, String rawKey) {
        DormVisitorLeaveRequest req = request == null ? new DormVisitorLeaveRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormDailySupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long visitorId = ValueFormats.requireId(id, "访客登记ID");
        LocalDateTime actualLeaveAt = req.getActualLeaveAt() == null
                ? LocalDateTime.now() : req.getActualLeaveAt();
        String reason = DormDailySupport.reasonOrDefault(req.getReason(),
                DormDailyConstants.DEFAULT_VISITOR_LEAVE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormDailyConstants.ACTION_LEAVE,
                DormDailySupport.str(resolvedCompanyId), DormDailySupport.str(visitorId),
                DormDailySupport.dateTime(actualLeaveAt), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormVisitor current = requireAccessible(resolvedCompanyId, visitorId);
        if (DormDailyConstants.VISITOR_STATUS_LEFT.equals(current.getStatus())) {
            throw new ServiceException("访客已离开，不允许重复登记离开");
        }
        if (!DormDailyConstants.VISITOR_STATUS_ARRIVED.equals(current.getStatus())) {
            throw new ServiceException("仅已到达(ARRIVED)状态的访客登记可登记离开");
        }
        if (current.getActualArrivalAt() != null
                && actualLeaveAt.isBefore(current.getActualArrivalAt())) {
            throw new ServiceException("实际离开时间不得早于实际到访时间");
        }
        DormVisitor patch = copyVisitor(current);
        patch.setActualLeaveAt(actualLeaveAt);
        txService.leave(current, patch, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormVisitor requireAccessible(Long companyId, Long visitorId) {
        DormVisitor visitor = visitorMapper.selectById(visitorId);
        if (visitor == null || !companyId.equals(visitor.getCompanyId())) {
            throw new ServiceException("宿舍访客登记不存在或无权访问");
        }
        return visitor;
    }

    /**
     * 被访员工在住校验：员工须存在同公司 CHECKED_IN 分配，且所选楼栋/房间与在住分配一致。
     */
    private void validateAccommodation(Long companyId, Long residentEmployeeId, Long buildingId, Long roomId) {
        DormBuilding building = buildingMapper.selectById(buildingId);
        if (building == null || !companyId.equals(building.getCompanyId())) {
            throw new ServiceException("楼栋不存在或无权访问");
        }
        DormRoom room = roomMapper.selectById(roomId);
        if (room == null || !companyId.equals(room.getCompanyId())) {
            throw new ServiceException("房间不存在或无权访问");
        }
        if (!buildingId.equals(room.getBuildingId())) {
            throw new ServiceException("房间不属于所选楼栋");
        }
        List<DormAllocation> allocations = allocationMapper.selectList(
                Wrappers.<DormAllocation>lambdaQuery()
                        .eq(DormAllocation::getCompanyId, companyId)
                        .eq(DormAllocation::getEmployeeId, residentEmployeeId)
                        .eq(DormAllocation::getStatus,
                                DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN));
        if (allocations == null || allocations.isEmpty()) {
            throw new ServiceException("被访员工当前无在住分配");
        }
        boolean matched = allocations.stream().anyMatch(item ->
                buildingId.equals(item.getBuildingId()) && roomId.equals(item.getRoomId()));
        if (!matched) {
            throw new ServiceException("被访员工当前住宿分配与所选楼栋/房间不一致");
        }
    }

    private static Fields normalizeFields(DormVisitorUpsertRequest request) {
        Fields fields = new Fields();
        fields.residentEmployeeId = ValueFormats.requireId(request.getResidentEmployeeId(), "被访员工ID");
        fields.buildingId = ValueFormats.requireId(request.getBuildingId(), "楼栋ID");
        fields.roomId = ValueFormats.requireId(request.getRoomId(), "房间ID");
        fields.visitorName = ValueFormats.requireText(request.getVisitorName(), "访客姓名",
                DormDailyConstants.VISITOR_NAME_MAX_LEN);
        fields.visitorMobile = ValueFormats.trimToNull(request.getVisitorMobile(),
                DormDailyConstants.MOBILE_MAX_LEN, "访客手机号");
        fields.visitorOrg = ValueFormats.trimToNull(request.getVisitorOrg(),
                DormDailyConstants.VISITOR_ORG_MAX_LEN, "访客单位");
        fields.relationshipDesc = ValueFormats.trimToNull(request.getRelationshipDesc(),
                DormDailyConstants.RELATIONSHIP_MAX_LEN, "与被访人关系");
        fields.visitReason = ValueFormats.trimToNull(request.getVisitReason(),
                DormDailyConstants.VISIT_REASON_MAX_LEN, "来访事由");
        fields.expectedArrivalAt = request.getExpectedArrivalAt();
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                DormDailyConstants.REMARK_MAX_LEN, "备注");
        return fields;
    }

    /** 仅覆盖访客基础字段；被访员工/楼栋/房间/登记人/状态不随编辑变更。 */
    private static void applyFields(DormVisitor entity, Fields fields) {
        entity.setVisitorName(fields.visitorName);
        entity.setVisitorMobile(fields.visitorMobile);
        entity.setVisitorOrg(fields.visitorOrg);
        entity.setRelationshipDesc(fields.relationshipDesc);
        entity.setVisitReason(fields.visitReason);
        entity.setExpectedArrivalAt(fields.expectedArrivalAt);
        entity.setRemark(fields.remark);
    }

    private static DormVisitor copyVisitor(DormVisitor source) {
        DormVisitor copy = new DormVisitor();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setVisitorRecordNo(source.getVisitorRecordNo());
        copy.setResidentEmployeeId(source.getResidentEmployeeId());
        copy.setVisitorName(source.getVisitorName());
        copy.setVisitorMobile(source.getVisitorMobile());
        copy.setVisitorOrg(source.getVisitorOrg());
        copy.setRelationshipDesc(source.getRelationshipDesc());
        copy.setBuildingId(source.getBuildingId());
        copy.setRoomId(source.getRoomId());
        copy.setVisitReason(source.getVisitReason());
        copy.setExpectedArrivalAt(source.getExpectedArrivalAt());
        copy.setActualArrivalAt(source.getActualArrivalAt());
        copy.setActualLeaveAt(source.getActualLeaveAt());
        copy.setStatus(source.getStatus());
        copy.setConfirmedBy(source.getConfirmedBy());
        copy.setConfirmedAt(source.getConfirmedAt());
        copy.setRecordedBy(source.getRecordedBy());
        copy.setRemark(source.getRemark());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    private static String fingerprint(String action, Long companyId, Long visitorId, Fields fields,
                                      Long recordedBy, String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action,
                DormDailySupport.str(companyId), DormDailySupport.str(visitorId),
                DormDailySupport.str(fields.residentEmployeeId),
                DormDailySupport.str(fields.buildingId), DormDailySupport.str(fields.roomId),
                fields.visitorName, fields.visitorMobile, fields.visitorOrg,
                fields.relationshipDesc, fields.visitReason,
                DormDailySupport.dateTime(fields.expectedArrivalAt),
                DormDailySupport.str(recordedBy), fields.remark, reason));
    }

    private DormVisitorVO toVO(DormVisitor visitor) {
        DormVisitorVO vo = new DormVisitorVO();
        vo.setId(ValueFormats.id(visitor.getId()));
        vo.setCompanyId(ValueFormats.id(visitor.getCompanyId()));
        vo.setVisitorRecordNo(visitor.getVisitorRecordNo());
        vo.setResidentEmployeeId(ValueFormats.id(visitor.getResidentEmployeeId()));
        vo.setVisitorName(visitor.getVisitorName());
        vo.setVisitorMobile(visitor.getVisitorMobile());
        vo.setVisitorOrg(visitor.getVisitorOrg());
        vo.setRelationshipDesc(visitor.getRelationshipDesc());
        vo.setBuildingId(ValueFormats.id(visitor.getBuildingId()));
        vo.setRoomId(ValueFormats.id(visitor.getRoomId()));
        vo.setVisitReason(visitor.getVisitReason());
        vo.setExpectedArrivalAt(ValueFormats.dateTime(visitor.getExpectedArrivalAt()));
        vo.setActualArrivalAt(ValueFormats.dateTime(visitor.getActualArrivalAt()));
        vo.setActualLeaveAt(ValueFormats.dateTime(visitor.getActualLeaveAt()));
        vo.setStatus(visitor.getStatus());
        vo.setConfirmedBy(ValueFormats.id(visitor.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(visitor.getConfirmedAt()));
        vo.setRecordedBy(ValueFormats.id(visitor.getRecordedBy()));
        vo.setRemark(visitor.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(visitor.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(visitor.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long residentEmployeeId;
        private Long buildingId;
        private Long roomId;
        private String visitorName;
        private String visitorMobile;
        private String visitorOrg;
        private String relationshipDesc;
        private String visitReason;
        private LocalDateTime expectedArrivalAt;
        private String remark;
    }
}
