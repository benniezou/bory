package com.bory.gad.vehicle.operation.service.impl;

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
import com.bory.gad.vehicle.constants.VehicleConstants;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.operation.constants.VehicleEnergyConstants;
import com.bory.gad.vehicle.operation.domain.VehicleEnergyRecord;
import com.bory.gad.vehicle.operation.dto.VehicleEnergyQuery;
import com.bory.gad.vehicle.operation.dto.VehicleEnergyUpsertRequest;
import com.bory.gad.vehicle.operation.mapper.VehicleEnergyRecordMapper;
import com.bory.gad.vehicle.operation.service.IVehicleEnergyService;
import com.bory.gad.vehicle.operation.vo.VehicleEnergyRecordVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 车辆能源补给记录编排（gad_vehicle_energy_record）。
 *
 * <p>状态流转：DRAFT（草稿，可修改/确认）→ CONFIRMED（已确认，可冲销）→ REVERSED（已冲销，不可再改）；
 * 新建缺省直接落 CONFIRMED。同公司同来源类型下 external_transaction_no 非空时唯一（幂等防重）。
 */
@Service
public class VehicleEnergyServiceImpl implements IVehicleEnergyService {

    private static final String BIZ = VehicleEnergyTxService.BIZ;

    private final VehicleEnergyTxService txService;

    private final VehicleEnergyRecordMapper energyMapper;

    private final VehicleMapper vehicleMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public VehicleEnergyServiceImpl(VehicleEnergyTxService txService,
                                    VehicleEnergyRecordMapper energyMapper,
                                    VehicleMapper vehicleMapper,
                                    IdempotencyGuard idempotencyGuard,
                                    CompanyScopeResolver companyScopeResolver,
                                    BusinessNumberGenerator numberGenerator) {
        this.txService = txService;
        this.energyMapper = energyMapper;
        this.vehicleMapper = vehicleMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleEnergyRecordVO> page(VehicleEnergyQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleEnergyRecord> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleEnergyRecord>lambdaQuery()
                .eq(VehicleEnergyRecord::getCompanyId, companyId)
                .eq(query.getSiteId() != null, VehicleEnergyRecord::getSiteId, query.getSiteId())
                .eq(query.getVehicleId() != null, VehicleEnergyRecord::getVehicleId, query.getVehicleId())
                .eq(StringUtils.hasText(query.getEnergyType()), VehicleEnergyRecord::getEnergyType,
                        upperOrNull(query.getEnergyType()))
                .eq(StringUtils.hasText(query.getSourceType()), VehicleEnergyRecord::getSourceType,
                        upperOrNull(query.getSourceType()))
                .eq(StringUtils.hasText(query.getRecordStatus()), VehicleEnergyRecord::getRecordStatus,
                        upperOrNull(query.getRecordStatus()))
                .orderByDesc(VehicleEnergyRecord::getSupplyAt)
                .orderByDesc(VehicleEnergyRecord::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(VehicleEnergyRecord::getEnergyRecordNo, kw).or()
                    .like(VehicleEnergyRecord::getExternalTransactionNo, kw).or()
                    .like(VehicleEnergyRecord::getEnergyCardNo, kw));
        }
        IPage<VehicleEnergyRecord> source = txService.selectPage(page, wrapper);
        Page<VehicleEnergyRecordVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleEnergyRecordVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireRecord(company, id));
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(VehicleEnergyUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(VehicleEnergyConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        VehicleEnergyRecord record = new VehicleEnergyRecord();
        record.setCompanyId(companyId);
        applyFields(companyId, record, request, null);
        record.setRecordStatus(normalizeCreatableStatus(request.getRecordStatus()));
        record.setRecordedBy(operator.getOperatorId());
        record.setEnergyRecordNo(numberGenerator.next(VehicleEnergyConstants.NUMBER_ENERGY, null));
        return String.valueOf(txService.create(record, operator, key, fingerprint));
    }

    @Override
    public void update(VehicleEnergyUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少能源记录ID");
        }
        String fingerprint = upsertFingerprint(VehicleEnergyConstants.ACTION_UPDATE, companyId,
                request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleEnergyRecord current = requireRecord(companyId, request.getId());
        if (!VehicleEnergyConstants.STATUS_DRAFT.equals(current.getRecordStatus())) {
            throw new ServiceException("仅草稿状态的能源记录可修改，当前状态：" + current.getRecordStatus());
        }
        VehicleEnergyRecord patch = new VehicleEnergyRecord();
        patch.setId(current.getId());
        applyFields(companyId, patch, request, current.getId());
        txService.updateDraft(companyId, current, patch, operator, key, fingerprint);
    }

    private void applyFields(Long companyId, VehicleEnergyRecord target, VehicleEnergyUpsertRequest request,
                             Long excludeId) {
        target.setSiteId(ValueFormats.requireId(request.getSiteId(), "站点ID"));
        Long vehicleId = ValueFormats.requireId(request.getVehicleId(), "车辆ID");
        requireUsableVehicle(companyId, vehicleId);
        target.setVehicleId(vehicleId);
        target.setEnergyType(normalizeEnergyType(request.getEnergyType()));
        if (request.getSupplyAt() == null) {
            throw new ServiceException("加油/充电时间不能为空");
        }
        target.setSupplyAt(request.getSupplyAt());
        target.setSupplierId(request.getSupplierId());
        target.setSupplierName(ValueFormats.trimToNull(request.getSupplierName(), 128, "供应商名称"));
        target.setQuantity(ValueFormats.requirePositive(request.getQuantity(), "补给数量"));
        target.setUnitCode(ValueFormats.trimToNull(request.getUnitCode(), 16, "计量单位"));
        if (request.getUnitPrice() != null && request.getUnitPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("单价不能为负数");
        }
        target.setUnitPrice(request.getUnitPrice());
        if (request.getTotalAmount() == null) {
            throw new ServiceException("总金额不能为空");
        }
        if (request.getTotalAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("总金额不能为负数");
        }
        target.setTotalAmount(request.getTotalAmount());
        target.setCurrencyCode(ValueFormats.requireText(request.getCurrencyCode(), "币种", 8));
        if (request.getMileageReading() != null && request.getMileageReading().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("补给时累计里程不能为负数");
        }
        target.setMileageReading(request.getMileageReading());
        if (request.getOperatingHours() != null && request.getOperatingHours().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("补给时累计运行小时不能为负数");
        }
        target.setOperatingHours(request.getOperatingHours());
        target.setEnergyCardNo(ValueFormats.trimToNull(request.getEnergyCardNo(), 64, "能源卡号"));
        String externalTransactionNo = ValueFormats.trimToNull(request.getExternalTransactionNo(), 128, "外部交易流水号");
        String sourceType = normalizeSourceType(request.getSourceType());
        if (externalTransactionNo != null) {
            Long existed = energyMapper.selectCount(Wrappers.<VehicleEnergyRecord>lambdaQuery()
                    .eq(VehicleEnergyRecord::getCompanyId, companyId)
                    .eq(VehicleEnergyRecord::getSourceType, sourceType)
                    .eq(VehicleEnergyRecord::getExternalTransactionNo, externalTransactionNo)
                    .ne(excludeId != null, VehicleEnergyRecord::getId, excludeId));
            if (existed != null && existed > 0L) {
                throw new ServiceException("外部交易流水号已存在");
            }
        }
        target.setExternalTransactionNo(externalTransactionNo);
        target.setSourceType(sourceType);
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void confirm(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long recordId = ValueFormats.requireId(id, "能源记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleEnergyConstants.ACTION_CONFIRM,
                str(companyId), str(recordId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleEnergyRecord current = requireRecord(companyId, recordId);
        if (!VehicleEnergyConstants.STATUS_DRAFT.equals(current.getRecordStatus())) {
            throw new ServiceException("仅草稿状态的能源记录可确认，当前状态：" + current.getRecordStatus());
        }
        VehicleEnergyRecord patch = new VehicleEnergyRecord();
        patch.setRecordStatus(VehicleEnergyConstants.STATUS_CONFIRMED);
        txService.transition(companyId, recordId, VehicleEnergyConstants.STATUS_DRAFT, patch,
                VehicleEnergyConstants.ACTION_CONFIRM, null, operator, key, fingerprint);
    }

    @Override
    public void reverse(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long recordId = ValueFormats.requireId(id, "能源记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleEnergyConstants.ACTION_REVERSE,
                str(companyId), str(recordId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleEnergyRecord current = requireRecord(companyId, recordId);
        if (!VehicleEnergyConstants.STATUS_CONFIRMED.equals(current.getRecordStatus())) {
            throw new ServiceException("仅已确认的能源记录可冲销，当前状态：" + current.getRecordStatus());
        }
        VehicleEnergyRecord patch = new VehicleEnergyRecord();
        patch.setRecordStatus(VehicleEnergyConstants.STATUS_REVERSED);
        txService.transition(companyId, recordId, VehicleEnergyConstants.STATUS_CONFIRMED, patch,
                VehicleEnergyConstants.ACTION_REVERSE, null, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部方法

    private VehicleEnergyRecord requireRecord(Long companyId, Long id) {
        Long recordId = ValueFormats.requireId(id, "能源记录ID");
        VehicleEnergyRecord record = txService.selectInCompany(companyId, recordId);
        if (record == null) {
            throw new ServiceException("能源记录不存在或无权访问");
        }
        return record;
    }

    private Vehicle requireUsableVehicle(Long companyId, Long vehicleId) {
        Vehicle vehicle = vehicleMapper.selectById(vehicleId);
        if (vehicle == null || (vehicle.getDelFlag() != null && !"0".equals(vehicle.getDelFlag()))) {
            throw new ServiceException("车辆不存在或已删除");
        }
        if (!companyId.equals(vehicle.getCompanyId())) {
            throw new ServiceException("车辆不存在或无权访问");
        }
        if (VehicleConstants.STATUS_SCRAPPED.equals(vehicle.getVehicleStatus())) {
            throw new ServiceException("车辆已报废，不能登记能源记录");
        }
        return vehicle;
    }

    private static String normalizeEnergyType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("能源类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleEnergyConstants.ENERGY_TYPES.contains(normalized)) {
            throw new ServiceException("能源类型不正确，仅支持 GASOLINE/DIESEL/ELECTRIC/HYBRID/LPG/OTHER");
        }
        return normalized;
    }

    private static String normalizeSourceType(String value) {
        if (!StringUtils.hasText(value)) {
            return VehicleEnergyConstants.SOURCE_MANUAL;
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleEnergyConstants.SOURCE_TYPES.contains(normalized)) {
            throw new ServiceException("来源类型不正确，仅支持 MANUAL/CARD/API/IMPORT");
        }
        return normalized;
    }

    private static String normalizeCreatableStatus(String value) {
        if (!StringUtils.hasText(value)) {
            return VehicleEnergyConstants.STATUS_CONFIRMED;
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleEnergyConstants.CREATABLE_STATUSES.contains(normalized)) {
            throw new ServiceException("记录状态不正确，仅支持 DRAFT/CONFIRMED");
        }
        return normalized;
    }

    private String upsertFingerprint(String action, Long companyId, Long id, VehicleEnergyUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getSiteId()), str(request.getVehicleId()), trim(request.getEnergyType()),
                str(request.getSupplyAt()), str(request.getSupplierId()), trim(request.getSupplierName()),
                str(request.getQuantity()), trim(request.getUnitCode()), str(request.getUnitPrice()),
                str(request.getTotalAmount()), trim(request.getCurrencyCode()), str(request.getMileageReading()),
                str(request.getOperatingHours()), trim(request.getEnergyCardNo()),
                trim(request.getExternalTransactionNo()), trim(request.getSourceType()),
                trim(request.getRecordStatus()), trim(request.getRemark())));
    }

    private VehicleEnergyRecordVO toVO(VehicleEnergyRecord record) {
        VehicleEnergyRecordVO vo = new VehicleEnergyRecordVO();
        vo.setId(ValueFormats.id(record.getId()));
        vo.setCompanyId(ValueFormats.id(record.getCompanyId()));
        vo.setSiteId(ValueFormats.id(record.getSiteId()));
        vo.setVehicleId(ValueFormats.id(record.getVehicleId()));
        vo.setEnergyRecordNo(record.getEnergyRecordNo());
        vo.setEnergyType(record.getEnergyType());
        vo.setSupplyAt(ValueFormats.dateTime(record.getSupplyAt()));
        vo.setSupplierId(ValueFormats.id(record.getSupplierId()));
        vo.setSupplierName(record.getSupplierName());
        vo.setQuantity(ValueFormats.decimal(record.getQuantity()));
        vo.setUnitCode(record.getUnitCode());
        vo.setUnitPrice(ValueFormats.decimal(record.getUnitPrice()));
        vo.setTotalAmount(ValueFormats.decimal(record.getTotalAmount()));
        vo.setCurrencyCode(record.getCurrencyCode());
        vo.setMileageReading(ValueFormats.decimal(record.getMileageReading()));
        vo.setOperatingHours(ValueFormats.decimal(record.getOperatingHours()));
        vo.setEnergyCardNo(record.getEnergyCardNo());
        vo.setExternalTransactionNo(record.getExternalTransactionNo());
        vo.setSourceType(record.getSourceType());
        vo.setRecordStatus(record.getRecordStatus());
        vo.setRemark(record.getRemark());
        vo.setRecordedBy(ValueFormats.id(record.getRecordedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(record.getCreatedAt()));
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
