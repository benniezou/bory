package com.bory.gad.affair.mail.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.mail.constants.MailConstants;
import com.bory.gad.affair.mail.domain.MailHandover;
import com.bory.gad.affair.mail.domain.MailRegister;
import com.bory.gad.affair.mail.dto.MailActionRequest;
import com.bory.gad.affair.mail.dto.MailHandoverRequest;
import com.bory.gad.affair.mail.dto.MailQuery;
import com.bory.gad.affair.mail.dto.MailUpsertRequest;
import com.bory.gad.affair.mail.mapper.MailRegisterMapper;
import com.bory.gad.affair.mail.service.IMailService;
import com.bory.gad.affair.mail.vo.MailDetailVO;
import com.bory.gad.affair.mail.vo.MailHandoverVO;
import com.bory.gad.affair.mail.vo.MailRegisterVO;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 邮件快递收发登记编排（gad_mail_register / gad_mail_handover）。
 *
 * <p>状态流转：REGISTERED → RECEIVED → NOTIFIED → PICKED_UP → DELIVERED；
 * REGISTERED/RECEIVED/NOTIFIED/PICKED_UP → RETURNED；REGISTERED/RECEIVED/NOTIFIED → CANCELLED。
 * 仅 REGISTERED 可修改登记信息；交接登记按类型联动主档状态（RECEIVE→RECEIVED、DELIVER→DELIVERED、RETURN→RETURNED、TRANSFER 不改状态）。
 */
@Service
public class MailServiceImpl implements IMailService {

    private static final String BIZ = MailTxService.BIZ;

    private final MailTxService txService;

    private final MailRegisterMapper mailMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public MailServiceImpl(MailTxService txService, MailRegisterMapper mailMapper,
                           IdempotencyGuard idempotencyGuard, CompanyScopeResolver companyScopeResolver,
                           BusinessNumberGenerator numberGenerator) {
        this.txService = txService;
        this.mailMapper = mailMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MailRegisterVO> page(MailQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MailRegister> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MailRegister>lambdaQuery()
                .eq(MailRegister::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getMailType()), MailRegister::getMailType,
                        upperOrNull(query.getMailType()))
                .eq(StringUtils.hasText(query.getMailStatus()), MailRegister::getMailStatus,
                        upperOrNull(query.getMailStatus()))
                .eq(StringUtils.hasText(query.getMailCategory()), MailRegister::getMailCategory,
                        upperOrNull(query.getMailCategory()))
                .eq(query.getRecipientEmployeeId() != null, MailRegister::getRecipientEmployeeId,
                        query.getRecipientEmployeeId())
                .ge(query.getDateFrom() != null, MailRegister::getCreatedAt, query.getDateFrom())
                .le(query.getDateTo() != null, MailRegister::getCreatedAt, query.getDateTo())
                .orderByDesc(MailRegister::getCreatedAt)
                .orderByDesc(MailRegister::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MailRegister::getMailNo, kw).or()
                    .like(MailRegister::getTrackingNo, kw).or()
                    .like(MailRegister::getRecipientName, kw));
        }
        IPage<MailRegister> source = mailMapper.selectPage(page, wrapper);
        Page<MailRegisterVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toRegisterVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MailDetailVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        MailRegister mail = requireMail(company, id);
        MailDetailVO vo = new MailDetailVO();
        fillRegisterVO(vo, mail);
        List<MailHandover> handovers = txService.listHandovers(mail.getId());
        vo.setHandovers(handovers == null ? new ArrayList<>()
                : handovers.stream().map(this::toHandoverVO).collect(Collectors.toList()));
        return vo;
    }

    @Override
    public List<MailHandoverVO> handovers(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        MailRegister mail = requireMail(company, id);
        List<MailHandover> handovers = txService.listHandovers(mail.getId());
        if (handovers == null) {
            return new ArrayList<>();
        }
        return handovers.stream().map(this::toHandoverVO).collect(Collectors.toList());
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(MailUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(MailConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MailRegister mail = new MailRegister();
        mail.setCompanyId(companyId);
        applyMailFields(mail, request);
        mail.setRegisteredBy(operator.getOperatorId());
        mail.setMailStatus(MailConstants.STATUS_REGISTERED);
        mail.setMailNo(numberGenerator.next(MailConstants.NUMBER_MAIL, companyId));
        return String.valueOf(txService.create(mail, operator, key, fingerprint));
    }

    @Override
    public void update(MailUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少邮件登记ID");
        }
        String fingerprint = upsertFingerprint(MailConstants.ACTION_UPDATE, companyId, request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        MailRegister current = requireMail(companyId, request.getId());
        if (!MailConstants.STATUS_REGISTERED.equals(current.getMailStatus())) {
            throw new ServiceException("仅已登记的邮件快递可修改，当前状态：" + current.getMailStatus());
        }
        MailRegister patch = new MailRegister();
        patch.setId(current.getId());
        applyMailFields(patch, request);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.updateRegistered(companyId, current, patch, operator, key, fingerprint);
    }

    private void applyMailFields(MailRegister target, MailUpsertRequest request) {
        target.setSiteId(request.getSiteId());
        target.setMailType(normalizeMailType(request.getMailType()));
        target.setMailCategory(normalizeCategory(request.getMailCategory()));
        target.setTrackingNo(ValueFormats.trimToNull(request.getTrackingNo(), 128, "快递单号"));
        target.setCourierCompany(ValueFormats.trimToNull(request.getCourierCompany(), 128, "快递公司"));
        target.setSenderName(ValueFormats.trimToNull(request.getSenderName(), 128, "寄件人"));
        target.setSenderCompany(ValueFormats.trimToNull(request.getSenderCompany(), 128, "寄件单位"));
        target.setSenderContact(ValueFormats.trimToNull(request.getSenderContact(), 64, "寄件人联系方式"));
        target.setRecipientEmployeeId(request.getRecipientEmployeeId());
        target.setRecipientName(ValueFormats.requireText(request.getRecipientName(), "收件人姓名", 128));
        target.setRecipientDepartmentId(request.getRecipientDepartmentId());
        target.setRecipientMobile(ValueFormats.trimToNull(request.getRecipientMobile(), 64, "收件联系电话"));
        target.setReceivedLocationId(request.getReceivedLocationId());
        target.setReceivedAt(request.getReceivedAt());
        target.setSentAt(request.getSentAt());
        target.setMailDescription(ValueFormats.trimToNull(request.getMailDescription(), 1000, "邮件物品说明"));
        target.setMailQuantity(normalizeQuantity(request.getMailQuantity()));
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    private static int normalizeQuantity(Integer quantity) {
        int value = quantity == null ? 1 : quantity;
        if (value < 1) {
            throw new ServiceException("邮件件数必须大于等于 1");
        }
        return value;
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void receive(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long mailId = ValueFormats.requireId(id, "邮件登记ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MailConstants.ACTION_RECEIVE,
                str(companyId), str(mailId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        MailRegister current = requireMail(companyId, mailId);
        if (!MailConstants.STATUS_REGISTERED.equals(current.getMailStatus())) {
            throw new ServiceException("仅已登记的邮件快递可登记接收，当前状态：" + current.getMailStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        MailRegister patch = new MailRegister();
        patch.setMailStatus(MailConstants.STATUS_RECEIVED);
        patch.setReceivedAt(now);
        patch.setUpdatedAt(now);
        txService.transition(companyId, mailId, MailConstants.STATUS_REGISTERED, patch,
                MailConstants.ACTION_RECEIVE, null, operator, key, fingerprint);
    }

    @Override
    public void markNotified(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long mailId = ValueFormats.requireId(id, "邮件登记ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MailConstants.ACTION_NOTIFY,
                str(companyId), str(mailId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        MailRegister current = requireMail(companyId, mailId);
        if (!MailConstants.STATUS_RECEIVED.equals(current.getMailStatus())) {
            throw new ServiceException("仅已接收的邮件快递可登记通知取件，当前状态：" + current.getMailStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        MailRegister patch = new MailRegister();
        patch.setMailStatus(MailConstants.STATUS_NOTIFIED);
        patch.setNotifiedAt(now);
        patch.setUpdatedAt(now);
        txService.transition(companyId, mailId, MailConstants.STATUS_RECEIVED, patch,
                MailConstants.ACTION_NOTIFY, null, operator, key, fingerprint);
    }

    @Override
    public void pickup(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long mailId = ValueFormats.requireId(id, "邮件登记ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MailConstants.ACTION_PICKUP,
                str(companyId), str(mailId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        MailRegister current = requireMail(companyId, mailId);
        if (!MailConstants.STATUS_NOTIFIED.equals(current.getMailStatus())) {
            throw new ServiceException("仅已通知取件的邮件快递可登记领取，当前状态：" + current.getMailStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        MailRegister patch = new MailRegister();
        patch.setMailStatus(MailConstants.STATUS_PICKED_UP);
        patch.setPickedUpAt(now);
        patch.setUpdatedAt(now);
        txService.transition(companyId, mailId, MailConstants.STATUS_NOTIFIED, patch,
                MailConstants.ACTION_PICKUP, null, operator, key, fingerprint);
    }

    @Override
    public void deliver(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long mailId = ValueFormats.requireId(id, "邮件登记ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MailConstants.ACTION_DELIVER,
                str(companyId), str(mailId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        MailRegister current = requireMail(companyId, mailId);
        String status = current.getMailStatus();
        if (!MailConstants.STATUS_NOTIFIED.equals(status) && !MailConstants.STATUS_PICKED_UP.equals(status)) {
            throw new ServiceException("仅已通知或已领取的邮件快递可登记交付，当前状态：" + status);
        }
        LocalDateTime now = LocalDateTime.now();
        MailRegister patch = new MailRegister();
        patch.setMailStatus(MailConstants.STATUS_DELIVERED);
        patch.setPickedUpAt(current.getPickedUpAt() == null ? now : current.getPickedUpAt());
        patch.setUpdatedAt(now);
        txService.transition(companyId, mailId, status, patch, MailConstants.ACTION_DELIVER, null,
                operator, key, fingerprint);
    }

    @Override
    public void returnMail(Long companyIdRaw, Long id, MailActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long mailId = ValueFormats.requireId(id, "邮件登记ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = actionReason(request);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MailConstants.ACTION_RETURN,
                str(companyId), str(mailId), reason));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        MailRegister current = requireMail(companyId, mailId);
        if (!MailConstants.RETURNABLE_STATUSES.contains(current.getMailStatus())) {
            throw new ServiceException("当前状态不可退回，当前状态：" + current.getMailStatus());
        }
        MailRegister patch = new MailRegister();
        patch.setMailStatus(MailConstants.STATUS_RETURNED);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, mailId, current.getMailStatus(), patch,
                MailConstants.ACTION_RETURN, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, MailActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long mailId = ValueFormats.requireId(id, "邮件登记ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = actionReason(request);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MailConstants.ACTION_CANCEL,
                str(companyId), str(mailId), reason));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        MailRegister current = requireMail(companyId, mailId);
        if (!MailConstants.CANCELLABLE_STATUSES.contains(current.getMailStatus())) {
            throw new ServiceException("当前状态不可取消，当前状态：" + current.getMailStatus());
        }
        MailRegister patch = new MailRegister();
        patch.setMailStatus(MailConstants.STATUS_CANCELLED);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, mailId, current.getMailStatus(), patch,
                MailConstants.ACTION_CANCEL, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 交接登记

    @Override
    public String addHandover(Long companyIdRaw, Long id, MailHandoverRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long mailId = ValueFormats.requireId(id, "邮件登记ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String type = normalizeHandoverType(request.getHandoverType());
        String toPersonName = ValueFormats.requireText(request.getToPersonName(), "接收人姓名", 128);
        String fromPersonName = ValueFormats.trimToNull(request.getFromPersonName(), 128, "交出人姓名");
        if (fromPersonName == null) {
            fromPersonName = operator.getOperatorName();
        }
        String handoverRemark = ValueFormats.trimToNull(request.getHandoverRemark(), 1000, "交接说明");
        LocalDateTime handoverAt = request.getHandoverAt() == null ? LocalDateTime.now() : request.getHandoverAt();
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MailConstants.ACTION_HANDOVER,
                str(companyId), str(mailId), type, str(request.getFromPersonId()), fromPersonName,
                str(request.getToPersonId()), toPersonName, str(handoverAt),
                str(request.getHandoverLocationId()), str(request.getSignatureFileRelationId()),
                str(handoverRemark)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MailRegister current = requireMail(companyId, mailId);
        String status = current.getMailStatus();
        if (MailConstants.STATUS_CANCELLED.equals(status)) {
            throw new ServiceException("邮件已取消，不能登记交接");
        }
        LocalDateTime now = LocalDateTime.now();
        MailRegister mailPatch = null;
        if (MailConstants.HANDOVER_RECEIVE.equals(type)) {
            if (!MailConstants.STATUS_REGISTERED.equals(status)) {
                throw new ServiceException("当前状态不能登记接收交接，当前状态：" + status);
            }
            mailPatch = new MailRegister();
            mailPatch.setMailStatus(MailConstants.STATUS_RECEIVED);
            mailPatch.setReceivedAt(now);
            mailPatch.setUpdatedAt(now);
        } else if (MailConstants.HANDOVER_DELIVER.equals(type)) {
            if (!MailConstants.STATUS_NOTIFIED.equals(status) && !MailConstants.STATUS_PICKED_UP.equals(status)) {
                throw new ServiceException("当前状态不能登记交付交接，当前状态：" + status);
            }
            mailPatch = new MailRegister();
            mailPatch.setMailStatus(MailConstants.STATUS_DELIVERED);
            mailPatch.setPickedUpAt(current.getPickedUpAt() == null ? now : current.getPickedUpAt());
            mailPatch.setUpdatedAt(now);
        } else if (MailConstants.HANDOVER_RETURN.equals(type)) {
            if (!MailConstants.RETURNABLE_STATUSES.contains(status)) {
                throw new ServiceException("当前状态不能登记退回交接，当前状态：" + status);
            }
            mailPatch = new MailRegister();
            mailPatch.setMailStatus(MailConstants.STATUS_RETURNED);
            mailPatch.setUpdatedAt(now);
        }
        MailHandover handover = new MailHandover();
        handover.setHandoverType(type);
        handover.setFromPersonId(request.getFromPersonId());
        handover.setFromPersonName(fromPersonName);
        handover.setToPersonId(request.getToPersonId());
        handover.setToPersonName(toPersonName);
        handover.setHandoverAt(handoverAt);
        handover.setHandoverLocationId(request.getHandoverLocationId());
        handover.setSignatureFileRelationId(request.getSignatureFileRelationId());
        handover.setHandoverRemark(handoverRemark);
        handover.setRecordedBy(operator.getOperatorId());
        return String.valueOf(txService.addHandover(companyId, current, mailPatch, handover, operator,
                key, fingerprint));
    }

    // ------------------------------------------------------------ 内部方法

    private MailRegister requireMail(Long companyId, Long id) {
        Long mailId = ValueFormats.requireId(id, "邮件登记ID");
        MailRegister mail = txService.selectInCompany(companyId, mailId);
        if (mail == null) {
            throw new ServiceException("邮件快递登记不存在或无权访问");
        }
        return mail;
    }

    private String upsertFingerprint(String action, Long companyId, Long id, MailUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getSiteId()), trim(request.getMailType()), trim(request.getMailCategory()),
                str(request.getTrackingNo()), str(request.getCourierCompany()), str(request.getSenderName()),
                str(request.getSenderCompany()), str(request.getSenderContact()),
                str(request.getRecipientEmployeeId()), str(request.getRecipientName()),
                str(request.getRecipientDepartmentId()), str(request.getRecipientMobile()),
                str(request.getReceivedLocationId()), str(request.getReceivedAt()), str(request.getSentAt()),
                str(request.getMailDescription()), str(request.getMailQuantity()), str(request.getRemark())));
    }

    private static String actionReason(MailActionRequest request) {
        if (request == null) {
            return null;
        }
        String reason = firstNonBlank(request.getReason(), request.getComment(), request.getRemark());
        return ValueFormats.trimToNull(reason, 1000, "原因");
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }
        return null;
    }

    private static String normalizeMailType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("邮件类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!MailConstants.MAIL_TYPES.contains(normalized)) {
            throw new ServiceException("邮件类型不正确，仅支持 INCOMING/OUTGOING/INTERNAL");
        }
        return normalized;
    }

    private static String normalizeCategory(String value) {
        if (!StringUtils.hasText(value)) {
            return MailConstants.CATEGORY_PARCEL;
        }
        String normalized = value.trim().toUpperCase();
        if (!MailConstants.MAIL_CATEGORIES.contains(normalized)) {
            throw new ServiceException("邮件分类不正确，仅支持 LETTER/PARCEL/DOCUMENT/OTHER");
        }
        return normalized;
    }

    private static String normalizeHandoverType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("交接类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!MailConstants.HANDOVER_TYPES.contains(normalized)) {
            throw new ServiceException("交接类型不正确，仅支持 RECEIVE/TRANSFER/DELIVER/RETURN");
        }
        return normalized;
    }

    private MailRegisterVO toRegisterVO(MailRegister mail) {
        MailRegisterVO vo = new MailRegisterVO();
        fillRegisterVO(vo, mail);
        return vo;
    }

    private void fillRegisterVO(MailRegisterVO vo, MailRegister mail) {
        vo.setId(ValueFormats.id(mail.getId()));
        vo.setCompanyId(ValueFormats.id(mail.getCompanyId()));
        vo.setSiteId(ValueFormats.id(mail.getSiteId()));
        vo.setMailNo(mail.getMailNo());
        vo.setMailType(mail.getMailType());
        vo.setMailCategory(mail.getMailCategory());
        vo.setTrackingNo(mail.getTrackingNo());
        vo.setCourierCompany(mail.getCourierCompany());
        vo.setSenderName(mail.getSenderName());
        vo.setSenderCompany(mail.getSenderCompany());
        vo.setSenderContact(mail.getSenderContact());
        vo.setRecipientEmployeeId(ValueFormats.id(mail.getRecipientEmployeeId()));
        vo.setRecipientName(mail.getRecipientName());
        vo.setRecipientDepartmentId(ValueFormats.id(mail.getRecipientDepartmentId()));
        vo.setRecipientMobile(mail.getRecipientMobile());
        vo.setReceivedLocationId(ValueFormats.id(mail.getReceivedLocationId()));
        vo.setReceivedAt(ValueFormats.dateTime(mail.getReceivedAt()));
        vo.setSentAt(ValueFormats.dateTime(mail.getSentAt()));
        vo.setMailDescription(mail.getMailDescription());
        vo.setMailQuantity(mail.getMailQuantity());
        vo.setMailStatus(mail.getMailStatus());
        vo.setNotifiedAt(ValueFormats.dateTime(mail.getNotifiedAt()));
        vo.setPickedUpAt(ValueFormats.dateTime(mail.getPickedUpAt()));
        vo.setRemark(mail.getRemark());
        vo.setRegisteredBy(ValueFormats.id(mail.getRegisteredBy()));
        vo.setCreatedAt(ValueFormats.dateTime(mail.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(mail.getUpdatedAt()));
    }

    private MailHandoverVO toHandoverVO(MailHandover handover) {
        MailHandoverVO vo = new MailHandoverVO();
        vo.setId(ValueFormats.id(handover.getId()));
        vo.setCompanyId(ValueFormats.id(handover.getCompanyId()));
        vo.setMailId(ValueFormats.id(handover.getMailId()));
        vo.setHandoverType(handover.getHandoverType());
        vo.setFromPersonId(ValueFormats.id(handover.getFromPersonId()));
        vo.setFromPersonName(handover.getFromPersonName());
        vo.setToPersonId(ValueFormats.id(handover.getToPersonId()));
        vo.setToPersonName(handover.getToPersonName());
        vo.setHandoverAt(ValueFormats.dateTime(handover.getHandoverAt()));
        vo.setHandoverLocationId(ValueFormats.id(handover.getHandoverLocationId()));
        vo.setSignatureFileRelationId(ValueFormats.id(handover.getSignatureFileRelationId()));
        vo.setHandoverRemark(handover.getHandoverRemark());
        vo.setRecordedBy(ValueFormats.id(handover.getRecordedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(handover.getCreatedAt()));
        return vo;
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String upperOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : null;
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
