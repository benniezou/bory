package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenArea;
import com.bory.gad.canteen.base.dto.CanteenAreaQuery;
import com.bory.gad.canteen.base.dto.CanteenAreaUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.mapper.CanteenAreaMapper;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.service.ICanteenAreaService;
import com.bory.gad.canteen.base.vo.CanteenAreaVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 员工餐厅区域编排：区域属于餐厅且编码在餐厅内唯一、不可修改；
 * 座位容量不得超过所属餐厅最大就餐容量；已关闭餐厅禁止维护区域。
 */
@Service
public class CanteenAreaServiceImpl implements ICanteenAreaService {

    private static final String BIZ = CanteenBaseConstants.BIZ_AREA;

    private final CanteenAreaTxService txService;

    private final CanteenAreaMapper areaMapper;

    private final CanteenMapper canteenMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenAreaServiceImpl(CanteenAreaTxService txService, CanteenAreaMapper areaMapper,
                                  CanteenMapper canteenMapper, IdempotencyGuard idempotencyGuard,
                                  CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.areaMapper = areaMapper;
        this.canteenMapper = canteenMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenAreaVO> page(CanteenAreaQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenSupport.pageNum(query.getPageNum());
        long pageSize = CanteenSupport.pageSize(query.getPageSize());
        Page<CanteenArea> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<CanteenArea>lambdaQuery()
                .eq(CanteenArea::getCompanyId, companyId)
                .eq(query.getCanteenId() != null, CanteenArea::getCanteenId, query.getCanteenId())
                .eq(StringUtils.hasText(query.getAreaType()), CanteenArea::getAreaType,
                        CanteenSupport.normalizeOptionalOrNull(query.getAreaType(),
                                CanteenBaseConstants.AREA_TYPES, "区域类型"))
                .eq(StringUtils.hasText(query.getStatus()), CanteenArea::getStatus,
                        CanteenSupport.normalizeOptionalOrNull(query.getStatus(),
                                CanteenBaseConstants.ACTIVE_INACTIVE_STATUSES, "区域状态"))
                .orderByDesc(CanteenArea::getCreatedAt)
                .orderByDesc(CanteenArea::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenArea::getAreaCode, keyword)
                    .or().like(CanteenArea::getAreaName, keyword));
        }
        IPage<CanteenArea> source = areaMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenAreaVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<CanteenArea> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenAreaVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        Long areaId = ValueFormats.requireId(id, "区域ID");
        return toVO(requireAccessible(resolvedCompanyId, areaId));
    }

    @Override
    public String create(CanteenAreaUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long canteenId = ValueFormats.requireId(request.getCanteenId(), "餐厅ID");
        Canteen canteen = requireCanteen(companyId, canteenId);
        if (CanteenBaseConstants.CANTEEN_STATUS_CLOSED.equals(canteen.getStatus())) {
            throw new ServiceException("已关闭餐厅不允许维护区域");
        }
        Fields fields = normalizeFields(request);
        if (fields.areaCode == null) {
            throw new ServiceException("区域编码不能为空");
        }
        checkSeatingCapacity(fields.seatingCapacity, canteen);
        String initialStatus = fields.status == null
                ? CanteenBaseConstants.STATUS_ACTIVE : fields.status;
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_CREATE, companyId, null, canteenId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireUniqueCode(canteenId, fields.areaCode);
        CanteenArea area = new CanteenArea();
        area.setCompanyId(companyId);
        area.setCanteenId(canteenId);
        area.setAreaCode(fields.areaCode);
        applyFields(area, fields);
        area.setStatus(initialStatus);
        String afterJson = CanteenSupport.areaSnapshot(area);
        return String.valueOf(txService.create(area, afterJson, reason, operator, key, fingerprint));
    }

    @Override
    public void update(CanteenAreaUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long areaId = ValueFormats.requireId(request.getId(), "区域ID");
        Fields fields = normalizeFields(request);
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        CanteenArea current = requireAccessible(companyId, areaId);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_UPDATE, companyId, areaId,
                current.getCanteenId(), fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        if (request.getCanteenId() != null && !request.getCanteenId().equals(current.getCanteenId())) {
            throw new ServiceException("区域所属餐厅不允许修改");
        }
        Canteen canteen = requireCanteen(companyId, current.getCanteenId());
        if (CanteenBaseConstants.CANTEEN_STATUS_CLOSED.equals(canteen.getStatus())) {
            throw new ServiceException("已关闭餐厅不允许维护区域");
        }
        if (fields.areaCode != null && !fields.areaCode.equals(current.getAreaCode())) {
            throw new ServiceException("区域编码不允许修改");
        }
        if (fields.status != null && !fields.status.equals(current.getStatus())) {
            throw new ServiceException("区域状态请通过状态变更接口维护");
        }
        checkSeatingCapacity(fields.seatingCapacity, canteen);
        String beforeJson = CanteenSupport.areaSnapshot(current);
        CanteenArea after = CanteenSupport.copyArea(current);
        applyFields(after, fields);
        String afterJson = CanteenSupport.areaSnapshot(after);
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
        Long areaId = ValueFormats.requireId(id, "区域ID");
        String targetStatus = CanteenSupport.normalizeRequired(
                CanteenSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                CanteenBaseConstants.ACTIVE_INACTIVE_STATUSES, "目标状态");
        String reason = CanteenSupport.reasonOrDefault(
                CanteenSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                CanteenBaseConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_STATUS,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(areaId), targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenArea current = requireAccessible(resolvedCompanyId, areaId);
        if (targetStatus.equals(current.getStatus())) {
            throw new ServiceException("区域状态不能从 " + current.getStatus() + " 变更为 " + targetStatus);
        }
        if (!CanteenBaseConstants.canTransitActiveInactive(current.getStatus(), targetStatus)) {
            throw new ServiceException("区域状态不允许从 " + current.getStatus()
                    + " 变更为 " + targetStatus);
        }
        String beforeJson = CanteenSupport.areaSnapshot(current);
        CanteenArea after = CanteenSupport.copyArea(current);
        after.setStatus(targetStatus);
        String afterJson = CanteenSupport.areaSnapshot(after);
        txService.transition(current, targetStatus, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private Canteen requireCanteen(Long companyId, Long canteenId) {
        Canteen canteen = canteenMapper.selectById(canteenId);
        if (canteen == null || !companyId.equals(canteen.getCompanyId())) {
            throw new ServiceException("餐厅不存在或无权访问");
        }
        return canteen;
    }

    private CanteenArea requireAccessible(Long companyId, Long areaId) {
        CanteenArea area = areaMapper.selectById(areaId);
        if (area == null || !companyId.equals(area.getCompanyId())) {
            throw new ServiceException("区域不存在或无权访问");
        }
        return area;
    }

    private void requireUniqueCode(Long canteenId, String areaCode) {
        Long count = areaMapper.selectCount(Wrappers.<CanteenArea>lambdaQuery()
                .eq(CanteenArea::getCanteenId, canteenId)
                .eq(CanteenArea::getAreaCode, areaCode));
        if (count != null && count > 0L) {
            throw new ServiceException("区域编码已存在");
        }
    }

    private static void checkSeatingCapacity(Integer seatingCapacity, Canteen canteen) {
        if (seatingCapacity != null && canteen.getCapacity() != null
                && seatingCapacity > canteen.getCapacity()) {
            throw new ServiceException("座位容量不能超过餐厅最大就餐容量");
        }
    }

    private static Fields normalizeFields(CanteenAreaUpsertRequest request) {
        Fields fields = new Fields();
        fields.areaCode = ValueFormats.trimToNull(request.getAreaCode(),
                CanteenBaseConstants.CODE_MAX_LEN, "区域编码");
        fields.areaName = ValueFormats.requireText(request.getAreaName(), "区域名称",
                CanteenBaseConstants.NAME_MAX_LEN);
        String areaType = CanteenSupport.trimToNull(request.getAreaType());
        fields.areaType = areaType == null ? CanteenBaseConstants.AREA_TYPE_DINING
                : CanteenSupport.normalizeRequired(areaType, CanteenBaseConstants.AREA_TYPES, "区域类型");
        fields.locationId = request.getLocationId();
        CanteenSupport.checkOptionalId(fields.locationId, "区域地点ID");
        if (request.getSeatingCapacity() != null && request.getSeatingCapacity() < 0) {
            throw new ServiceException("座位容量不能为负数");
        }
        fields.seatingCapacity = CanteenSupport.integerNotNegative(request.getSeatingCapacity(), 0,
                "座位容量");
        fields.status = CanteenSupport.normalizeOptionalOrNull(request.getStatus(),
                CanteenBaseConstants.ACTIVE_INACTIVE_STATUSES, "区域状态");
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                CanteenBaseConstants.REMARK_SHORT_MAX_LEN, "备注");
        return fields;
    }

    private static void applyFields(CanteenArea area, Fields fields) {
        area.setAreaName(fields.areaName);
        area.setAreaType(fields.areaType);
        area.setLocationId(fields.locationId);
        area.setSeatingCapacity(fields.seatingCapacity);
        area.setRemark(fields.remark);
    }

    private static String fingerprint(String action, Long companyId, Long areaId, Long canteenId,
                                      Fields fields, String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, CanteenSupport.str(companyId),
                CanteenSupport.str(areaId), CanteenSupport.str(canteenId), fields.areaCode,
                fields.areaName, fields.areaType, CanteenSupport.str(fields.locationId),
                CanteenSupport.str(fields.seatingCapacity), fields.status, fields.remark, reason));
    }

    private CanteenAreaVO toVO(CanteenArea area) {
        CanteenAreaVO vo = new CanteenAreaVO();
        vo.setId(ValueFormats.id(area.getId()));
        vo.setCompanyId(ValueFormats.id(area.getCompanyId()));
        vo.setCanteenId(ValueFormats.id(area.getCanteenId()));
        vo.setAreaCode(area.getAreaCode());
        vo.setAreaName(area.getAreaName());
        vo.setAreaType(area.getAreaType());
        vo.setLocationId(ValueFormats.id(area.getLocationId()));
        vo.setSeatingCapacity(area.getSeatingCapacity());
        vo.setStatus(area.getStatus());
        vo.setRemark(area.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(area.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(area.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String areaCode;
        private String areaName;
        private String areaType;
        private Long locationId;
        private Integer seatingCapacity;
        private String status;
        private String remark;
    }
}
