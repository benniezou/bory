package com.bory.gad.resource.usage.service.impl;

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
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceBooking;
import com.bory.gad.resource.usage.dto.ResourceBookingActionRequest;
import com.bory.gad.resource.usage.dto.ResourceBookingQuery;
import com.bory.gad.resource.usage.dto.ResourceBookingUpsertRequest;
import com.bory.gad.resource.usage.mapper.ResourceBookingMapper;
import com.bory.gad.resource.usage.service.IResourceBookingService;
import com.bory.gad.resource.usage.vo.ResourceBookingVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 共享资源预约编排（gad_resource_booking）。
 *
 * <p>流程：DRAFT → SUBMITTED（仅申请人）→ CONFIRMED/REJECTED（确认人不得为申请人，确认前校验同一资源
 * 时段冲突：CONFIRMED/IN_USE 且区间重叠）→ IN_USE（签到）→ COMPLETED（签退）；
 * CONFIRMED 可标记 NO_SHOW；DRAFT/SUBMITTED/CONFIRMED 可取消（必填取消原因）。
 * 仅管理形态为 SHARED 且状态非 DRAFT/SCRAPPED/CLOSED 的资源允许预约；预约本身不改变资源主状态。
 */
@Service
public class ResourceBookingServiceImpl implements IResourceBookingService {

    private static final String BIZ = ResourceBookingTxService.BIZ;

    private final ResourceBookingTxService txService;

    private final ResourceBookingMapper bookingMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceBookingServiceImpl(ResourceBookingTxService txService,
                                      ResourceBookingMapper bookingMapper,
                                      ResourceArchiveMapper archiveMapper,
                                      BusinessNumberGenerator numberGenerator,
                                      IdempotencyGuard idempotencyGuard,
                                      CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.bookingMapper = bookingMapper;
        this.archiveMapper = archiveMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ResourceBookingVO> page(ResourceBookingQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = UsageSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceBooking> page = new Page<>(pageNum, pageSize);
        String keyword = UsageSupport.trimToNull(query.getKeyword());
        var wrapper = Wrappers.<ResourceBooking>lambdaQuery()
                .eq(ResourceBooking::getCompanyId, companyId)
                .eq(query.getResourceId() != null, ResourceBooking::getResourceId, query.getResourceId())
                .eq(StringUtils.hasText(query.getStatus()), ResourceBooking::getStatus,
                        UsageSupport.upperOrNull(query.getStatus()))
                .eq(query.getApplicantId() != null, ResourceBooking::getApplicantId, query.getApplicantId())
                .and(keyword != null, w -> w
                        .like(ResourceBooking::getBookingNo, keyword)
                        .or()
                        .like(ResourceBooking::getBookingPurpose, keyword))
                .orderByDesc(ResourceBooking::getCreatedAt)
                .orderByDesc(ResourceBooking::getId);
        IPage<ResourceBooking> source = bookingMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceBookingVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(ResourceBookingServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceBookingVO detail(Long companyId, Long id) {
        ResourceBooking booking = requireAccessible(companyId, id, false);
        return toVO(booking);
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ResourceBookingUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = UsageSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ResourceBooking booking = buildFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_CREATE,
                UsageSupport.str(companyId), bookingFingerprint(booking)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireBookableResource(companyId, booking.getResourceId());
        String bookingNo = numberGenerator.next(UsageConstants.NUMBER_BOOKING, null);
        if (!StringUtils.hasText(bookingNo)) {
            throw new ServiceException("预约单号生成失败");
        }
        booking.setCompanyId(companyId);
        booking.setBookingNo(bookingNo);
        booking.setApplicantId(operator.getOperatorId());
        booking.setStatus(UsageConstants.BOOKING_STATUS_DRAFT);
        return String.valueOf(txService.create(booking, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ResourceBookingUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long bookingId = ValueFormats.requireId(id, "预约单ID");
        Long companyId = UsageSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ResourceBooking patch = buildFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_UPDATE,
                UsageSupport.str(bookingId), UsageSupport.str(companyId), bookingFingerprint(patch)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceBooking current = requireAccessible(companyId, bookingId, true);
        if (!UsageConstants.BOOKING_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的预约允许修改，当前状态：" + current.getStatus());
        }
        requireBookableResource(companyId, patch.getResourceId());
        patch.setId(current.getId());
        txService.update(current, patch, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void submit(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long bookingId = ValueFormats.requireId(id, "预约单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_SUBMIT,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(bookingId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceBooking current = requireAccessible(resolvedCompanyId, bookingId, true);
        if (!UsageConstants.BOOKING_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的预约允许提交，当前状态：" + current.getStatus());
        }
        if (current.getApplicantId() == null
                || !current.getApplicantId().equals(operator.getOperatorId())) {
            throw new ServiceException("仅申请人可提交预约");
        }
        txService.submit(current, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long bookingId = ValueFormats.requireId(id, "预约单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_CONFIRM,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(bookingId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceBooking current = requireAccessible(resolvedCompanyId, bookingId, true);
        if (!UsageConstants.BOOKING_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交状态的预约允许确认，当前状态：" + current.getStatus());
        }
        if (current.getApplicantId() != null
                && current.getApplicantId().equals(operator.getOperatorId())) {
            throw new ServiceException("确认人不得为申请人");
        }
        Long conflictCount = bookingMapper.selectCount(Wrappers.<ResourceBooking>lambdaQuery()
                .eq(ResourceBooking::getCompanyId, resolvedCompanyId)
                .eq(ResourceBooking::getResourceId, current.getResourceId())
                .in(ResourceBooking::getStatus, UsageConstants.BOOKING_CONFLICT_STATUSES)
                .lt(ResourceBooking::getStartAt, current.getEndAt())
                .gt(ResourceBooking::getEndAt, current.getStartAt())
                .ne(ResourceBooking::getId, current.getId()));
        if (conflictCount != null && conflictCount > 0L) {
            throw new ServiceException("预约时段冲突");
        }
        txService.confirm(current, operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyId, Long id, ResourceBookingActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long bookingId = ValueFormats.requireId(id, "预约单ID");
        String reason = ValueFormats.requireText(
                UsageSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                "驳回原因", UsageConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_REJECT,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(bookingId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceBooking current = requireAccessible(resolvedCompanyId, bookingId, true);
        if (!UsageConstants.BOOKING_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交状态的预约允许驳回，当前状态：" + current.getStatus());
        }
        txService.reject(current, reason, operator, key, fingerprint);
    }

    @Override
    public void checkin(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long bookingId = ValueFormats.requireId(id, "预约单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_CHECKIN,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(bookingId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceBooking current = requireAccessible(resolvedCompanyId, bookingId, true);
        if (!UsageConstants.BOOKING_STATUS_CONFIRMED.equals(current.getStatus())) {
            throw new ServiceException("仅已确认状态的预约允许签到，当前状态：" + current.getStatus());
        }
        txService.checkin(current, operator, key, fingerprint);
    }

    @Override
    public void checkout(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long bookingId = ValueFormats.requireId(id, "预约单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_CHECKOUT,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(bookingId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceBooking current = requireAccessible(resolvedCompanyId, bookingId, true);
        if (!UsageConstants.BOOKING_STATUS_IN_USE.equals(current.getStatus())) {
            throw new ServiceException("仅使用中的预约允许签退，当前状态：" + current.getStatus());
        }
        txService.checkout(current, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, ResourceBookingActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long bookingId = ValueFormats.requireId(id, "预约单ID");
        String reason = ValueFormats.requireText(
                UsageSupport.firstNonBlank(request.getCancelReason(), request.getChangeReason(),
                        request.getReason()),
                "取消原因", UsageConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_CANCEL,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(bookingId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceBooking current = requireAccessible(resolvedCompanyId, bookingId, true);
        if (!UsageConstants.BOOKING_CANCELLABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("当前状态不允许取消预约：" + current.getStatus());
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    @Override
    public void noshow(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long bookingId = ValueFormats.requireId(id, "预约单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_NOSHOW,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(bookingId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceBooking current = requireAccessible(resolvedCompanyId, bookingId, true);
        if (!UsageConstants.BOOKING_STATUS_CONFIRMED.equals(current.getStatus())) {
            throw new ServiceException("仅已确认状态的预约允许标记爽约，当前状态：" + current.getStatus());
        }
        txService.noshow(current, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验与装配

    private ResourceBooking requireAccessible(Long companyId, Long id, boolean write) {
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        Long bookingId = ValueFormats.requireId(id, "预约单ID");
        ResourceBooking booking = bookingMapper.selectById(bookingId);
        if (booking == null || !resolvedCompanyId.equals(booking.getCompanyId())) {
            throw new ServiceException("预约单不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return booking;
    }

    private ResourceArchive requireBookableResource(Long companyId, Long resourceId) {
        Long resolvedResourceId = ValueFormats.requireId(resourceId, "预约资源ID");
        ResourceArchive resource = archiveMapper.selectById(resolvedResourceId);
        if (resource == null || !companyId.equals(resource.getCompanyId())) {
            throw new ServiceException("预约资源不存在或无权访问");
        }
        if (!UsageConstants.MODE_SHARED.equals(resource.getManagementMode())) {
            throw new ServiceException("仅共享资源可预约");
        }
        if (UsageConstants.RESOURCE_BLOCKED_STATUSES.contains(resource.getStatus())) {
            throw new ServiceException("资源当前状态不允许预约：" + resource.getStatus());
        }
        return resource;
    }

    private static ResourceBooking buildFields(ResourceBookingUpsertRequest request) {
        Long resourceId = ValueFormats.requireId(request.getResourceId(), "预约资源ID");
        UsageSupport.checkOptionalId(request.getApplicantDeptId(), "申请部门ID");
        String bookingPurpose = ValueFormats.requireText(request.getBookingPurpose(), "预约用途",
                UsageConstants.PURPOSE_MAX_LEN);
        LocalDateTime startAt = request.getStartAt();
        LocalDateTime endAt = request.getEndAt();
        if (startAt == null) {
            throw new ServiceException("预约开始时间不能为空");
        }
        if (endAt == null) {
            throw new ServiceException("预约结束时间不能为空");
        }
        if (!startAt.isBefore(endAt)) {
            throw new ServiceException("预约结束时间必须晚于开始时间");
        }
        BigDecimal bookingQty = request.getBookingQty() == null
                ? BigDecimal.ONE : ValueFormats.requirePositive(request.getBookingQty(), "预约数量");
        Integer attendeeCount = request.getAttendeeCount();
        if (attendeeCount != null && attendeeCount < 0) {
            throw new ServiceException("使用人数不能为负数");
        }
        ResourceBooking booking = new ResourceBooking();
        booking.setResourceId(resourceId);
        booking.setApplicantDeptId(request.getApplicantDeptId());
        booking.setBookingPurpose(bookingPurpose);
        booking.setStartAt(startAt);
        booking.setEndAt(endAt);
        booking.setBookingQty(bookingQty);
        booking.setAttendeeCount(attendeeCount);
        booking.setRuleVersion(request.getRuleVersion());
        return booking;
    }

    private static String bookingFingerprint(ResourceBooking booking) {
        return UsageSupport.listFingerprint(Arrays.asList(
                UsageSupport.str(booking.getResourceId()),
                UsageSupport.str(booking.getApplicantDeptId()),
                booking.getBookingPurpose(),
                UsageSupport.str(booking.getStartAt()),
                UsageSupport.str(booking.getEndAt()),
                UsageSupport.str(booking.getBookingQty()),
                UsageSupport.str(booking.getAttendeeCount()),
                UsageSupport.str(booking.getRuleVersion())));
    }

    private static ResourceBookingVO toVO(ResourceBooking booking) {
        ResourceBookingVO vo = new ResourceBookingVO();
        vo.setId(ValueFormats.id(booking.getId()));
        vo.setCompanyId(ValueFormats.id(booking.getCompanyId()));
        vo.setBookingNo(booking.getBookingNo());
        vo.setResourceId(ValueFormats.id(booking.getResourceId()));
        vo.setApplicantId(ValueFormats.id(booking.getApplicantId()));
        vo.setApplicantDeptId(ValueFormats.id(booking.getApplicantDeptId()));
        vo.setBookingPurpose(booking.getBookingPurpose());
        vo.setStartAt(ValueFormats.dateTime(booking.getStartAt()));
        vo.setEndAt(ValueFormats.dateTime(booking.getEndAt()));
        vo.setBookingQty(ValueFormats.decimal(booking.getBookingQty()));
        vo.setAttendeeCount(booking.getAttendeeCount());
        vo.setStatus(booking.getStatus());
        vo.setSubmittedAt(ValueFormats.dateTime(booking.getSubmittedAt()));
        vo.setConfirmedBy(ValueFormats.id(booking.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(booking.getConfirmedAt()));
        vo.setCheckedInAt(ValueFormats.dateTime(booking.getCheckedInAt()));
        vo.setCheckedOutAt(ValueFormats.dateTime(booking.getCheckedOutAt()));
        vo.setCancelReason(booking.getCancelReason());
        vo.setRuleVersion(booking.getRuleVersion());
        vo.setCreatedAt(ValueFormats.dateTime(booking.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(booking.getUpdatedAt()));
        return vo;
    }
}
