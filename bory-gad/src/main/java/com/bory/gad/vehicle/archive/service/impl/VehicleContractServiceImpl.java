package com.bory.gad.vehicle.archive.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.vehicle.archive.constants.VehicleContractConstants;
import com.bory.gad.vehicle.archive.domain.VehicleContract;
import com.bory.gad.vehicle.archive.dto.VehicleContractQuery;
import com.bory.gad.vehicle.archive.dto.VehicleContractUpsertRequest;
import com.bory.gad.vehicle.archive.mapper.VehicleContractMapper;
import com.bory.gad.vehicle.archive.service.IVehicleContractService;
import com.bory.gad.vehicle.archive.vo.VehicleContractVO;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 车辆租赁及外包合同编排（gad_vehicle_contract）。
 *
 * <p>状态流转：DRAFT → ACTIVE → TERMINATED；仅 DRAFT 可修改，company_id/vehicle_id 创建后不可变。
 * 车辆存在性复用既有车辆主档只读校验，不修改旧车辆表。
 */
@Service
public class VehicleContractServiceImpl implements IVehicleContractService {

    private static final String BIZ = VehicleContractTxService.BIZ;

    private final VehicleContractTxService txService;

    private final VehicleContractMapper contractMapper;

    private final VehicleMapper vehicleMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public VehicleContractServiceImpl(VehicleContractTxService txService, VehicleContractMapper contractMapper,
                                      VehicleMapper vehicleMapper, IdempotencyGuard idempotencyGuard,
                                      CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.contractMapper = contractMapper;
        this.vehicleMapper = vehicleMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleContractVO> page(VehicleContractQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleContract> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleContract>lambdaQuery()
                .eq(VehicleContract::getCompanyId, companyId)
                .eq(query.getVehicleId() != null, VehicleContract::getVehicleId, query.getVehicleId())
                .eq(StringUtils.hasText(query.getContractType()), VehicleContract::getContractType,
                        upperOrNull(query.getContractType()))
                .eq(StringUtils.hasText(query.getContractStatus()), VehicleContract::getContractStatus,
                        upperOrNull(query.getContractStatus()))
                .orderByDesc(VehicleContract::getCreatedAt)
                .orderByDesc(VehicleContract::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(VehicleContract::getContractNo, kw).or()
                    .like(VehicleContract::getSupplierName, kw));
        }
        IPage<VehicleContract> source = contractMapper.selectPage(page, wrapper);
        Page<VehicleContractVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleContractVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireContract(company, id));
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(VehicleContractUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(VehicleContractConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        VehicleContract contract = new VehicleContract();
        contract.setCompanyId(companyId);
        applyFields(contract, request, null);
        requireVehicle(companyId, contract.getVehicleId());
        requireContractNoUnique(companyId, contract.getContractNo(), null);
        contract.setContractStatus(VehicleContractConstants.STATUS_DRAFT);
        return String.valueOf(txService.create(contract, operator, key, fingerprint));
    }

    @Override
    public void update(VehicleContractUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少车辆合同ID");
        }
        String fingerprint = upsertFingerprint(VehicleContractConstants.ACTION_UPDATE, companyId,
                request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleContract current = requireContract(companyId, request.getId());
        if (!VehicleContractConstants.STATUS_DRAFT.equals(current.getContractStatus())) {
            throw new ServiceException("仅草稿状态的车辆合同可修改，当前状态：" + current.getContractStatus());
        }
        if (request.getVehicleId() != null && !Objects.equals(request.getVehicleId(), current.getVehicleId())) {
            throw new ServiceException("合同车辆不允许修改");
        }
        VehicleContract patch = new VehicleContract();
        patch.setId(current.getId());
        applyFields(patch, request, current.getVehicleId());
        requireContractNoUnique(companyId, patch.getContractNo(), current.getId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.updateDraft(companyId, current, patch, operator, key, fingerprint);
    }

    private void applyFields(VehicleContract target, VehicleContractUpsertRequest request, Long fallbackVehicleId) {
        target.setSiteId(ValueFormats.requireId(request.getSiteId(), "站点ID"));
        Long vehicleId = request.getVehicleId() != null ? request.getVehicleId() : fallbackVehicleId;
        target.setVehicleId(ValueFormats.requireId(vehicleId, "车辆ID"));
        target.setContractType(normalizeContractType(request.getContractType()));
        target.setContractNo(ValueFormats.requireText(request.getContractNo(), "合同编号", 64));
        target.setSupplierId(request.getSupplierId());
        target.setSupplierName(ValueFormats.trimToNull(request.getSupplierName(), 128, "供应商名称"));
        LocalDate startDate = request.getStartDate();
        if (startDate == null) {
            throw new ServiceException("合同开始日期不能为空");
        }
        LocalDate endDate = request.getEndDate();
        if (endDate != null && endDate.isBefore(startDate)) {
            throw new ServiceException("合同结束日期不能早于开始日期");
        }
        target.setStartDate(startDate);
        target.setEndDate(endDate);
        target.setSettlementMethod(normalizeSettlementMethod(request.getSettlementMethod()));
        if (request.getContractAmount() != null && request.getContractAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("合同金额不能为负数");
        }
        target.setContractAmount(request.getContractAmount());
        target.setCurrencyCode(ValueFormats.trimToNull(request.getCurrencyCode(), 8, "币种编码"));
        target.setFileRelationId(request.getFileRelationId());
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void activate(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long contractId = ValueFormats.requireId(id, "车辆合同ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleContractConstants.ACTION_ACTIVATE,
                str(companyId), str(contractId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleContract current = requireContract(companyId, contractId);
        if (!VehicleContractConstants.STATUS_DRAFT.equals(current.getContractStatus())) {
            throw new ServiceException("仅草稿状态的车辆合同可生效，当前状态：" + current.getContractStatus());
        }
        VehicleContract patch = new VehicleContract();
        patch.setContractStatus(VehicleContractConstants.STATUS_ACTIVE);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, contractId, VehicleContractConstants.STATUS_DRAFT, patch,
                VehicleContractConstants.ACTION_ACTIVATE, null, operator, key, fingerprint);
    }

    @Override
    public void terminate(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long contractId = ValueFormats.requireId(id, "车辆合同ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reasonText = ValueFormats.requireText(reason, "终止原因", 1000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleContractConstants.ACTION_TERMINATE,
                str(companyId), str(contractId), reasonText));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleContract current = requireContract(companyId, contractId);
        if (!VehicleContractConstants.STATUS_ACTIVE.equals(current.getContractStatus())) {
            throw new ServiceException("仅生效状态的车辆合同可终止，当前状态：" + current.getContractStatus());
        }
        VehicleContract patch = new VehicleContract();
        patch.setContractStatus(VehicleContractConstants.STATUS_TERMINATED);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, contractId, VehicleContractConstants.STATUS_ACTIVE, patch,
                VehicleContractConstants.ACTION_TERMINATE, reasonText, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部方法

    private VehicleContract requireContract(Long companyId, Long id) {
        Long contractId = ValueFormats.requireId(id, "车辆合同ID");
        VehicleContract contract = txService.selectInCompany(companyId, contractId);
        if (contract == null) {
            throw new ServiceException("车辆合同不存在或无权访问");
        }
        return contract;
    }

    private void requireContractNoUnique(Long companyId, String contractNo, Long excludeId) {
        Long count = contractMapper.selectCount(Wrappers.<VehicleContract>lambdaQuery()
                .eq(VehicleContract::getCompanyId, companyId)
                .eq(VehicleContract::getContractNo, contractNo)
                .ne(excludeId != null, VehicleContract::getId, excludeId));
        if (count != null && count > 0L) {
            throw new ServiceException("合同编号已存在");
        }
    }

    private void requireVehicle(Long companyId, Long vehicleId) {
        Vehicle vehicle = vehicleMapper.selectById(vehicleId);
        if (vehicle == null || !companyId.equals(vehicle.getCompanyId()) || isDeleted(vehicle)) {
            throw new ServiceException("车辆不存在或不属于当前公司");
        }
    }

    private static boolean isDeleted(Vehicle vehicle) {
        return StringUtils.hasText(vehicle.getDelFlag()) && !"0".equals(vehicle.getDelFlag());
    }

    private String upsertFingerprint(String action, Long companyId, Long id, VehicleContractUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getSiteId()), str(request.getVehicleId()), trim(request.getContractType()),
                trim(request.getContractNo()), str(request.getSupplierId()), trim(request.getSupplierName()),
                str(request.getStartDate()), str(request.getEndDate()), trim(request.getSettlementMethod()),
                str(request.getContractAmount()), trim(request.getCurrencyCode()),
                str(request.getFileRelationId()), trim(request.getRemark())));
    }

    private static String normalizeContractType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("合同类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleContractConstants.CONTRACT_TYPES.contains(normalized)) {
            throw new ServiceException("合同类型不正确，仅支持 LEASE/OUTSOURCE/OTHER");
        }
        return normalized;
    }

    private static String normalizeSettlementMethod(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleContractConstants.SETTLEMENT_METHODS.contains(normalized)) {
            throw new ServiceException("结算方式不正确，仅支持 MONTHLY/DAILY/TRIP/FIXED/OTHER");
        }
        return normalized;
    }

    private VehicleContractVO toVO(VehicleContract contract) {
        VehicleContractVO vo = new VehicleContractVO();
        vo.setId(ValueFormats.id(contract.getId()));
        vo.setCompanyId(ValueFormats.id(contract.getCompanyId()));
        vo.setSiteId(ValueFormats.id(contract.getSiteId()));
        vo.setVehicleId(ValueFormats.id(contract.getVehicleId()));
        vo.setContractType(contract.getContractType());
        vo.setContractNo(contract.getContractNo());
        vo.setSupplierId(ValueFormats.id(contract.getSupplierId()));
        vo.setSupplierName(contract.getSupplierName());
        vo.setStartDate(contract.getStartDate() == null ? null : contract.getStartDate().toString());
        vo.setEndDate(contract.getEndDate() == null ? null : contract.getEndDate().toString());
        vo.setSettlementMethod(contract.getSettlementMethod());
        vo.setContractAmount(ValueFormats.decimal(contract.getContractAmount()));
        vo.setCurrencyCode(contract.getCurrencyCode());
        vo.setContractStatus(contract.getContractStatus());
        vo.setFileRelationId(ValueFormats.id(contract.getFileRelationId()));
        vo.setRemark(contract.getRemark());
        vo.setCreatedBy(ValueFormats.id(contract.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(contract.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(contract.getUpdatedAt()));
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
