package com.bory.gad.base.supplier.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.base.supplier.constants.SupplierConstants;
import com.bory.gad.base.supplier.domain.Supplier;
import com.bory.gad.base.supplier.domain.SupplierContact;
import com.bory.gad.base.supplier.dto.SupplierContactUpsertRequest;
import com.bory.gad.base.supplier.mapper.GadSupplierContactMapper;
import com.bory.gad.base.supplier.mapper.GadSupplierMapper;
import com.bory.gad.base.supplier.service.ISupplierContactService;
import com.bory.gad.base.supplier.support.SupplierMaskSupport;
import com.bory.gad.base.supplier.vo.SupplierContactVO;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** GAD 供应商联系人服务（默认脱敏，明文由控制层鉴权并审计；同供应商唯一启用主要联系人）。 */
@Service("gadSupplierContactServiceImpl")
public class SupplierContactServiceImpl implements ISupplierContactService {

    private static final String BIZ = SupplierConstants.BIZ_CONTACT;

    private static final String LABEL = "供应商联系人";

    private static final Set<String> CONTACT_ROLES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            "PURCHASE", "QUALITY", "FINANCE", "SALES", "GENERAL", "OTHER")));

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final GadSupplierMapper supplierMapper;

    private final GadSupplierContactMapper contactMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public SupplierContactServiceImpl(GadSupplierMapper supplierMapper, GadSupplierContactMapper contactMapper,
                                      AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.supplierMapper = supplierMapper;
        this.contactMapper = contactMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Override
    public List<SupplierContactVO> list(Long supplierId, boolean plaintext) {
        Supplier supplier = requireSupplier(supplierId);
        List<SupplierContact> contacts = contactMapper.selectList(Wrappers.<SupplierContact>lambdaQuery()
                .eq(SupplierContact::getSupplierId, supplier.getId())
                .orderByDesc(SupplierContact::getIsPrimary)
                .orderByAsc(SupplierContact::getCreatedAt)
                .orderByAsc(SupplierContact::getId));
        return contacts.stream().map(contact -> toVO(contact, plaintext)).collect(Collectors.toList());
    }

    @Override
    public SupplierContactVO detail(Long supplierId, Long contactId, boolean plaintext) {
        Supplier supplier = requireSupplier(supplierId);
        SupplierContact contact = requireContact(supplier.getId(), contactId);
        return toVO(contact, plaintext);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(Long supplierId, SupplierContactUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        Long sid = ValueFormats.requireId(supplierId, "供应商ID");
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(SupplierConstants.ACTION_CREATE, sid, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireSupplier(sid);
        SupplierContact contact = new SupplierContact();
        fillFields(contact, request, null, false);
        LocalDateTime now = LocalDateTime.now();
        contact.setSupplierId(sid);
        contact.setDelFlag("0");
        contact.setCreatedBy(operator.getOperatorId());
        contact.setUpdatedBy(operator.getOperatorId());
        contact.setCreatedAt(now);
        contact.setUpdatedAt(now);
        if (Integer.valueOf(1).equals(contact.getIsPrimary())) {
            clearPrimary(sid, null, operator, now);
        }
        try {
            contactMapper.insert(contact);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("该供应商已存在启用的主要联系人，请重试");
        }
        auditTrail.logStatus(BIZ, contact.getId(), StatusLog.DIM_BUSINESS,
                null, contact.getContactStatus(), SupplierConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, contact.getId(), operator.getOperatorId());
        return String.valueOf(contact.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long supplierId, Long contactId, SupplierContactUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        Long sid = ValueFormats.requireId(supplierId, "供应商ID");
        Long cid = ValueFormats.requireId(contactId, "联系人ID");
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(SupplierConstants.ACTION_UPDATE, sid, cid, request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        requireSupplier(sid);
        SupplierContact current = requireContact(sid, cid);
        SupplierContact patch = new SupplierContact();
        fillFields(patch, request, current, true);
        LocalDateTime now = LocalDateTime.now();
        if (Integer.valueOf(1).equals(patch.getIsPrimary())) {
            clearPrimary(sid, cid, operator, now);
        }
        int rows;
        try {
            rows = contactMapper.update(null, Wrappers.<SupplierContact>lambdaUpdate()
                    .set(SupplierContact::getContactName, patch.getContactName())
                    .set(SupplierContact::getContactPosition, patch.getContactPosition())
                    .set(SupplierContact::getContactRole, patch.getContactRole())
                    .set(SupplierContact::getDepartmentName, patch.getDepartmentName())
                    .set(SupplierContact::getPhone, patch.getPhone())
                    .set(SupplierContact::getMobile, patch.getMobile())
                    .set(SupplierContact::getEmail, patch.getEmail())
                    .set(SupplierContact::getFax, patch.getFax())
                    .set(SupplierContact::getIsPrimary, patch.getIsPrimary())
                    .set(SupplierContact::getContactStatus, patch.getContactStatus())
                    .set(SupplierContact::getRemark, patch.getRemark())
                    .set(SupplierContact::getUpdatedBy, operator.getOperatorId())
                    .set(SupplierContact::getUpdatedAt, now)
                    .eq(SupplierContact::getId, cid)
                    .eq(SupplierContact::getSupplierId, sid));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("该供应商已存在启用的主要联系人，请重试");
        }
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(BIZ, cid, StatusLog.DIM_BUSINESS,
                current.getContactStatus(), patch.getContactStatus(),
                SupplierConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, cid, operator.getOperatorId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long supplierId, Long contactId, String rawKey) {
        Long sid = ValueFormats.requireId(supplierId, "供应商ID");
        Long cid = ValueFormats.requireId(contactId, "联系人ID");
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, SupplierConstants.ACTION_DELETE,
                str(sid), str(cid)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        requireSupplier(sid);
        SupplierContact current = requireContact(sid, cid);
        int rows = contactMapper.update(null, Wrappers.<SupplierContact>lambdaUpdate()
                .set(SupplierContact::getDelFlag, "2")
                .set(SupplierContact::getUpdatedBy, operator.getOperatorId())
                .set(SupplierContact::getUpdatedAt, LocalDateTime.now())
                .eq(SupplierContact::getId, cid)
                .eq(SupplierContact::getSupplierId, sid));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(BIZ, cid, StatusLog.DIM_BUSINESS,
                current.getContactStatus(), SupplierConstants.STATUS_DELETED,
                SupplierConstants.ACTION_DELETE, operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, cid, operator.getOperatorId());
    }

    private void fillFields(SupplierContact target, SupplierContactUpsertRequest request,
                            SupplierContact current, boolean update) {
        target.setContactName(ValueFormats.requireText(request.getContactName(), "联系人姓名", 80));
        target.setContactPosition(ValueFormats.trimToNull(request.getContactPosition(), 80, "联系人职务"));
        String role = ValueFormats.trimToNull(request.getContactRole(), 30, "联系人角色");
        if (role != null) {
            role = role.toUpperCase();
            if (!CONTACT_ROLES.contains(role)) {
                throw new ServiceException("不支持的联系人角色：" + role);
            }
        }
        target.setContactRole(role);
        target.setDepartmentName(ValueFormats.trimToNull(request.getDepartmentName(), 100, "所属部门"));
        target.setPhone(ValueFormats.trimToNull(request.getPhone(), 30, "固定电话"));
        String mobile = ValueFormats.trimToNull(request.getMobile(), 30, "手机号");
        if (update && mobile != null && mobile.equals(SupplierMaskSupport.maskMobile(current.getMobile()))) {
            mobile = current.getMobile();
        }
        target.setMobile(mobile);
        String email = ValueFormats.trimToNull(request.getEmail(), 120, "邮箱");
        if (update && email != null && email.equals(SupplierMaskSupport.maskEmail(current.getEmail()))) {
            email = current.getEmail();
        }
        if (email != null && !EMAIL_PATTERN.matcher(email).matches()) {
            throw new ServiceException("邮箱格式不正确");
        }
        target.setEmail(email);
        target.setFax(ValueFormats.trimToNull(request.getFax(), 30, "传真"));
        String status;
        if (StringUtils.hasText(request.getContactStatus())) {
            status = request.getContactStatus().trim().toUpperCase();
            if (!SupplierConstants.STATUSES.contains(status)) {
                throw new ServiceException("不支持的联系人状态：" + status);
            }
        } else {
            status = current == null ? SupplierConstants.STATUS_ACTIVE : current.getContactStatus();
        }
        Integer primary = request.getIsPrimary() == null
                ? (current == null ? 0 : current.getIsPrimary()) : request.getIsPrimary();
        if (primary == null || (primary != 0 && primary != 1)) {
            throw new ServiceException("是否主要联系人取值不正确");
        }
        if (primary == 1 && !SupplierConstants.STATUS_ACTIVE.equals(status)) {
            throw new ServiceException("停用的联系人不能设为主要联系人");
        }
        target.setContactStatus(status);
        target.setIsPrimary(primary);
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 500, "备注"));
    }

    private void clearPrimary(Long supplierId, Long excludeId, OperatorContext operator, LocalDateTime now) {
        var wrapper = Wrappers.<SupplierContact>lambdaUpdate()
                .set(SupplierContact::getIsPrimary, 0)
                .set(SupplierContact::getUpdatedBy, operator.getOperatorId())
                .set(SupplierContact::getUpdatedAt, now)
                .eq(SupplierContact::getSupplierId, supplierId)
                .eq(SupplierContact::getIsPrimary, 1);
        if (excludeId != null) {
            wrapper.ne(SupplierContact::getId, excludeId);
        }
        contactMapper.update(null, wrapper);
    }

    private Supplier requireSupplier(Long supplierId) {
        Long sid = ValueFormats.requireId(supplierId, "供应商ID");
        Supplier supplier = supplierMapper.selectOne(Wrappers.<Supplier>lambdaQuery()
                .eq(Supplier::getId, sid)
                .last("LIMIT 1"));
        if (supplier == null) {
            throw new ServiceException("供应商不存在或已删除");
        }
        return supplier;
    }

    private SupplierContact requireContact(Long supplierId, Long contactId) {
        Long cid = ValueFormats.requireId(contactId, "联系人ID");
        SupplierContact contact = contactMapper.selectOne(Wrappers.<SupplierContact>lambdaQuery()
                .eq(SupplierContact::getId, cid)
                .eq(SupplierContact::getSupplierId, supplierId)
                .last("LIMIT 1"));
        if (contact == null) {
            throw new ServiceException("联系人不存在或不属于该供应商");
        }
        return contact;
    }

    private SupplierContactVO toVO(SupplierContact contact, boolean plaintext) {
        SupplierContactVO vo = new SupplierContactVO();
        vo.setId(ValueFormats.id(contact.getId()));
        vo.setSupplierId(ValueFormats.id(contact.getSupplierId()));
        vo.setContactName(contact.getContactName());
        vo.setContactPosition(contact.getContactPosition());
        vo.setContactRole(contact.getContactRole());
        vo.setDepartmentName(contact.getDepartmentName());
        vo.setPhone(contact.getPhone());
        vo.setMobile(plaintext ? contact.getMobile() : SupplierMaskSupport.maskMobile(contact.getMobile()));
        vo.setEmail(plaintext ? contact.getEmail() : SupplierMaskSupport.maskEmail(contact.getEmail()));
        vo.setFax(contact.getFax());
        vo.setIsPrimary(contact.getIsPrimary());
        vo.setContactStatus(contact.getContactStatus());
        vo.setRemark(contact.getRemark());
        vo.setCreatedBy(ValueFormats.id(contact.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(contact.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(contact.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(contact.getUpdatedAt()));
        return vo;
    }

    private String upsertFingerprint(String action, Long supplierId, Long contactId,
                                     SupplierContactUpsertRequest r) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(supplierId), str(contactId),
                trim(r.getContactName()), trim(r.getContactPosition()), trim(r.getContactRole()),
                trim(r.getDepartmentName()), trim(r.getPhone()), trim(r.getMobile()), trim(r.getEmail()),
                trim(r.getFax()), str(r.getIsPrimary()), trim(r.getContactStatus()), trim(r.getRemark())));
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
