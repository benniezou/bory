package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.dto.CanteenQuery;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.dto.CanteenUpsertRequest;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.service.ICanteenService;
import com.bory.gad.canteen.base.vo.CanteenVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 员工餐厅基础档案编排：餐厅编码用户录入、公司内唯一且不可修改；
 * 状态 DRAFT/ACTIVE/SUSPENDED/CLOSED 按矩阵流转，CLOSED 终态且禁止修改。
 */
@Service
public class CanteenServiceImpl implements ICanteenService {

    private static final String BIZ = CanteenBaseConstants.BIZ_CANTEEN;

    private final CanteenTxService txService;

    private final CanteenMapper canteenMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenServiceImpl(CanteenTxService txService, CanteenMapper canteenMapper,
                              IdempotencyGuard idempotencyGuard,
                              CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.canteenMapper = canteenMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenVO> page(CanteenQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenSupport.pageNum(query.getPageNum());
        long pageSize = CanteenSupport.pageSize(query.getPageSize());
        Page<Canteen> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<Canteen>lambdaQuery()
                .eq(Canteen::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getStatus()), Canteen::getStatus,
                        CanteenSupport.normalizeOptionalOrNull(query.getStatus(),
                                CanteenBaseConstants.CANTEEN_STATUSES, "餐厅状态"))
                .eq(StringUtils.hasText(query.getServiceMode()), Canteen::getServiceMode,
                        CanteenSupport.normalizeOptionalOrNull(query.getServiceMode(),
                                CanteenBaseConstants.SERVICE_MODES, "服务方式"))
                .orderByDesc(Canteen::getCreatedAt)
                .orderByDesc(Canteen::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(Canteen::getCanteenCode, keyword)
                    .or().like(Canteen::getCanteenName, keyword)
                    .or().like(Canteen::getAddressSnapshot, keyword));
        }
        IPage<Canteen> source = canteenMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<Canteen> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        Long canteenId = ValueFormats.requireId(id, "餐厅ID");
        return toVO(requireAccessible(resolvedCompanyId, canteenId));
    }

    @Override
    public String create(CanteenUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        if (fields.canteenCode == null) {
            throw new ServiceException("餐厅编码不能为空");
        }
        String initialStatus = fields.status == null
                ? CanteenBaseConstants.CANTEEN_STATUS_ACTIVE : fields.status;
        if (!CanteenBaseConstants.CANTEEN_STATUS_DRAFT.equals(initialStatus)
                && !CanteenBaseConstants.CANTEEN_STATUS_ACTIVE.equals(initialStatus)) {
            throw new ServiceException("新建餐厅状态仅支持 DRAFT 或 ACTIVE");
        }
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_CREATE, companyId, null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireUniqueCode(companyId, fields.canteenCode);
        Canteen canteen = new Canteen();
        canteen.setCompanyId(companyId);
        canteen.setCanteenCode(fields.canteenCode);
        applyFields(canteen, fields);
        canteen.setStatus(initialStatus);
        canteen.setCreatedBy(operator.getOperatorId());
        String afterJson = CanteenSupport.canteenSnapshot(canteen);
        return String.valueOf(txService.create(canteen, afterJson, reason, operator, key, fingerprint));
    }

    @Override
    public void update(CanteenUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long canteenId = ValueFormats.requireId(request.getId(), "餐厅ID");
        Fields fields = normalizeFields(request);
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_UPDATE, companyId, canteenId, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        Canteen current = requireAccessible(companyId, canteenId);
        if (CanteenBaseConstants.CANTEEN_STATUS_CLOSED.equals(current.getStatus())) {
            throw new ServiceException("已关闭餐厅不允许修改");
        }
        if (fields.canteenCode != null && !fields.canteenCode.equals(current.getCanteenCode())) {
            throw new ServiceException("餐厅编码不允许修改");
        }
        if (fields.status != null && !fields.status.equals(current.getStatus())) {
            throw new ServiceException("餐厅状态请通过状态变更接口维护");
        }
        if (!CanteenBaseConstants.CANTEEN_STATUS_DRAFT.equals(current.getStatus())) {
            if (fields.locationId != null && !fields.locationId.equals(current.getLocationId())) {
                throw new ServiceException("非草稿餐厅不允许变更地点或服务方式");
            }
            if (fields.serviceMode != null && !fields.serviceMode.equals(current.getServiceMode())) {
                throw new ServiceException("非草稿餐厅不允许变更地点或服务方式");
            }
        }
        String beforeJson = CanteenSupport.canteenSnapshot(current);
        Canteen after = CanteenSupport.copyCanteen(current);
        applyFields(after, fields);
        String afterJson = CanteenSupport.canteenSnapshot(after);
        txService.update(current, after, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long canteenId = ValueFormats.requireId(id, "餐厅ID");
        String targetStatus = CanteenSupport.normalizeRequired(
                CanteenSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                CanteenBaseConstants.CANTEEN_STATUSES, "目标状态");
        String reason = CanteenSupport.reasonOrDefault(
                CanteenSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                CanteenBaseConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_STATUS,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(canteenId), targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        Canteen current = requireAccessible(resolvedCompanyId, canteenId);
        if (targetStatus.equals(current.getStatus())) {
            throw new ServiceException("餐厅状态不能从 " + current.getStatus() + " 变更为 " + targetStatus);
        }
        if (!CanteenBaseConstants.canTransitCanteenStatus(current.getStatus(), targetStatus)) {
            throw new ServiceException("餐厅状态不允许从 " + current.getStatus()
                    + " 变更为 " + targetStatus);
        }
        String beforeJson = CanteenSupport.canteenSnapshot(current);
        Canteen after = CanteenSupport.copyCanteen(current);
        after.setStatus(targetStatus);
        String afterJson = CanteenSupport.canteenSnapshot(after);
        txService.transition(current, targetStatus, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private Canteen requireAccessible(Long companyId, Long canteenId) {
        Canteen canteen = canteenMapper.selectById(canteenId);
        if (canteen == null || !companyId.equals(canteen.getCompanyId())) {
            throw new ServiceException("餐厅不存在或无权访问");
        }
        return canteen;
    }

    private void requireUniqueCode(Long companyId, String canteenCode) {
        Long count = canteenMapper.selectCount(Wrappers.<Canteen>lambdaQuery()
                .eq(Canteen::getCompanyId, companyId)
                .eq(Canteen::getCanteenCode, canteenCode));
        if (count != null && count > 0L) {
            throw new ServiceException("餐厅编码已存在");
        }
    }

    private static Fields normalizeFields(CanteenUpsertRequest request) {
        Fields fields = new Fields();
        fields.canteenCode = ValueFormats.trimToNull(request.getCanteenCode(),
                CanteenBaseConstants.CODE_MAX_LEN, "餐厅编码");
        fields.canteenName = ValueFormats.requireText(request.getCanteenName(), "餐厅名称",
                CanteenBaseConstants.NAME_MAX_LEN);
        fields.locationId = ValueFormats.requireId(request.getLocationId(), "位置ID");
        fields.addressSnapshot = ValueFormats.trimToNull(request.getAddressSnapshot(),
                CanteenBaseConstants.ADDRESS_MAX_LEN, "地址快照");
        fields.contactPerson = ValueFormats.trimToNull(request.getContactPerson(),
                CanteenBaseConstants.CONTACT_PERSON_MAX_LEN, "联系人");
        fields.contactMobile = ValueFormats.trimToNull(request.getContactMobile(),
                CanteenBaseConstants.CONTACT_MOBILE_MAX_LEN, "联系电话");
        if (request.getCapacity() != null && request.getCapacity() <= 0) {
            throw new ServiceException("最大就餐容量必须大于 0");
        }
        fields.capacity = request.getCapacity();
        String serviceMode = CanteenSupport.trimToNull(request.getServiceMode());
        fields.serviceMode = serviceMode == null ? CanteenBaseConstants.SERVICE_MODE_DINE_IN
                : CanteenSupport.normalizeRequired(serviceMode, CanteenBaseConstants.SERVICE_MODES,
                "服务方式");
        fields.openingDate = request.getOpeningDate();
        fields.closingDate = request.getClosingDate();
        if (fields.openingDate != null && fields.closingDate != null
                && fields.closingDate.isBefore(fields.openingDate)) {
            throw new ServiceException("关闭日期不能早于启用日期");
        }
        fields.status = CanteenSupport.normalizeOptionalOrNull(request.getStatus(),
                CanteenBaseConstants.CANTEEN_STATUSES, "餐厅状态");
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                CanteenBaseConstants.REMARK_LONG_MAX_LEN, "备注");
        return fields;
    }

    private static void applyFields(Canteen canteen, Fields fields) {
        canteen.setCanteenName(fields.canteenName);
        canteen.setLocationId(fields.locationId);
        canteen.setAddressSnapshot(fields.addressSnapshot);
        canteen.setContactPerson(fields.contactPerson);
        canteen.setContactMobile(fields.contactMobile);
        canteen.setCapacity(fields.capacity);
        canteen.setServiceMode(fields.serviceMode);
        canteen.setOpeningDate(fields.openingDate);
        canteen.setClosingDate(fields.closingDate);
        canteen.setRemark(fields.remark);
    }

    private static String fingerprint(String action, Long companyId, Long canteenId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, CanteenSupport.str(companyId),
                CanteenSupport.str(canteenId), fields.canteenCode, fields.canteenName,
                CanteenSupport.str(fields.locationId), fields.addressSnapshot, fields.contactPerson,
                fields.contactMobile, CanteenSupport.str(fields.capacity), fields.serviceMode,
                CanteenSupport.date(fields.openingDate), CanteenSupport.date(fields.closingDate),
                fields.status, fields.remark, reason));
    }

    private CanteenVO toVO(Canteen canteen) {
        CanteenVO vo = new CanteenVO();
        vo.setId(ValueFormats.id(canteen.getId()));
        vo.setCompanyId(ValueFormats.id(canteen.getCompanyId()));
        vo.setCanteenCode(canteen.getCanteenCode());
        vo.setCanteenName(canteen.getCanteenName());
        vo.setLocationId(ValueFormats.id(canteen.getLocationId()));
        vo.setAddressSnapshot(canteen.getAddressSnapshot());
        vo.setContactPerson(canteen.getContactPerson());
        vo.setContactMobile(canteen.getContactMobile());
        vo.setCapacity(canteen.getCapacity());
        vo.setServiceMode(canteen.getServiceMode());
        vo.setOpeningDate(CanteenSupport.date(canteen.getOpeningDate()));
        vo.setClosingDate(CanteenSupport.date(canteen.getClosingDate()));
        vo.setStatus(canteen.getStatus());
        vo.setRemark(canteen.getRemark());
        vo.setCreatedBy(ValueFormats.id(canteen.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(canteen.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(canteen.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String canteenCode;
        private String canteenName;
        private Long locationId;
        private String addressSnapshot;
        private String contactPerson;
        private String contactMobile;
        private Integer capacity;
        private String serviceMode;
        private LocalDate openingDate;
        private LocalDate closingDate;
        private String status;
        private String remark;
    }
}
