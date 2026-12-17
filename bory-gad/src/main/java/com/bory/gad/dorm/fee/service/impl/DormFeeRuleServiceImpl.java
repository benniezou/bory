package com.bory.gad.dorm.fee.service.impl;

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
import com.bory.gad.dorm.base.domain.DormType;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.base.mapper.DormTypeMapper;
import com.bory.gad.dorm.fee.constants.DormFeeConstants;
import com.bory.gad.dorm.fee.domain.DormFeeRule;
import com.bory.gad.dorm.fee.dto.DormFeeRuleQuery;
import com.bory.gad.dorm.fee.dto.DormFeeRuleStatusRequest;
import com.bory.gad.dorm.fee.dto.DormFeeRuleUpsertRequest;
import com.bory.gad.dorm.fee.mapper.DormFeeRuleMapper;
import com.bory.gad.dorm.fee.service.IDormFeeRuleService;
import com.bory.gad.dorm.fee.vo.DormFeeRuleVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 宿舍收费标准编排（gad_dormitory_fee_rule）。
 *
 * <p>校验：rule_code 同公司唯一且不可变；fee_type/charge_method 枚举；unit_price ≥ 0；币种必填；
 * effective_from 必填、effective_to ≥ effective_from；楼栋/房间类型/房间（可选）须同公司且层级一致。
 * 状态机：DRAFT→ACTIVE、ACTIVE→INACTIVE、INACTIVE→ACTIVE，同状态拒绝；仅 DRAFT 可编辑。
 * 审计仅写 gad_status_log（业务类型 GAD_DORM_FEE_RULE）。
 */
@Service
public class DormFeeRuleServiceImpl implements IDormFeeRuleService {

    private static final String BIZ = DormFeeConstants.BIZ_FEE_RULE;

    private final DormFeeRuleTxService txService;

    private final DormFeeRuleMapper ruleMapper;

    private final DormBuildingMapper buildingMapper;

    private final DormTypeMapper typeMapper;

    private final DormRoomMapper roomMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormFeeRuleServiceImpl(DormFeeRuleTxService txService,
                                  DormFeeRuleMapper ruleMapper,
                                  DormBuildingMapper buildingMapper,
                                  DormTypeMapper typeMapper,
                                  DormRoomMapper roomMapper,
                                  IdempotencyGuard idempotencyGuard,
                                  CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.ruleMapper = ruleMapper;
        this.buildingMapper = buildingMapper;
        this.typeMapper = typeMapper;
        this.roomMapper = roomMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<DormFeeRuleVO> page(DormFeeRuleQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormFeeSupport.requireCompany(query.getCompanyId());
        long pageNum = DormFeeSupport.pageNum(query.getPageNum());
        long pageSize = DormFeeSupport.pageSize(query.getPageSize());
        Page<DormFeeRule> page = new Page<>(pageNum, pageSize);
        DormFeeSupport.checkOptionalId(query.getBuildingId(), "楼栋ID");
        DormFeeSupport.checkOptionalId(query.getRoomTypeId(), "房间类型ID");
        DormFeeSupport.checkOptionalId(query.getRoomId(), "房间ID");
        String feeType = StringUtils.hasText(query.getFeeType())
                ? DormFeeSupport.normalizeOptionalOrNull(query.getFeeType(),
                        DormFeeConstants.FEE_TYPES, "收费类型") : null;
        String status = StringUtils.hasText(query.getStatus())
                ? DormFeeSupport.normalizeOptionalOrNull(query.getStatus(),
                        DormFeeConstants.RULE_STATUSES, "收费标准状态") : null;
        var wrapper = Wrappers.<DormFeeRule>lambdaQuery()
                .eq(DormFeeRule::getCompanyId, companyId)
                .eq(feeType != null, DormFeeRule::getFeeType, feeType)
                .eq(query.getBuildingId() != null, DormFeeRule::getBuildingId, query.getBuildingId())
                .eq(query.getRoomTypeId() != null, DormFeeRule::getRoomTypeId, query.getRoomTypeId())
                .eq(query.getRoomId() != null, DormFeeRule::getRoomId, query.getRoomId())
                .eq(status != null, DormFeeRule::getStatus, status);
        LocalDate effectiveOn = query.getEffectiveOn();
        if (effectiveOn != null) {
            wrapper.le(DormFeeRule::getEffectiveFrom, effectiveOn)
                    .and(w -> w.isNull(DormFeeRule::getEffectiveTo)
                            .or().ge(DormFeeRule::getEffectiveTo, effectiveOn));
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormFeeRule::getRuleCode, keyword)
                    .or().like(DormFeeRule::getRuleName, keyword));
        }
        wrapper.orderByDesc(DormFeeRule::getCreatedAt).orderByDesc(DormFeeRule::getId);
        IPage<DormFeeRule> source = ruleMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormFeeRuleVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormFeeRule> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormFeeRuleVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormFeeSupport.requireCompany(companyId);
        Long ruleId = ValueFormats.requireId(id, "收费标准ID");
        return toVO(requireAccessible(resolvedCompanyId, ruleId));
    }

    // ------------------------------------------------------------ 新建（初始 DRAFT）

    @Override
    public String create(DormFeeRuleUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormFeeSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        String reason = DormFeeSupport.reasonOrDefault(request.getReason(),
                DormFeeConstants.DEFAULT_RULE_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormFeeConstants.ACTION_CREATE, companyId, null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        validateReferences(companyId, fields);
        assertRuleCodeUnique(companyId, fields.ruleCode, null);
        DormFeeRule rule = new DormFeeRule();
        rule.setCompanyId(companyId);
        applyFields(rule, fields);
        return String.valueOf(txService.create(rule, reason, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 编辑（仅 DRAFT，rule_code 不可变）

    @Override
    public void update(Long id, DormFeeRuleUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormFeeSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long ruleId = ValueFormats.requireId(id, "收费标准ID");
        Fields fields = normalizeFields(request);
        String reason = DormFeeSupport.reasonOrDefault(request.getReason(),
                DormFeeConstants.DEFAULT_RULE_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormFeeConstants.ACTION_UPDATE, companyId, ruleId, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormFeeRule current = requireAccessible(companyId, ruleId);
        if (!DormFeeConstants.isRuleEditable(current.getStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的收费标准可修改，当前状态：" + current.getStatus());
        }
        if (fields.ruleCode != null && !fields.ruleCode.equals(current.getRuleCode())) {
            throw new ServiceException("收费规则编码不允许修改");
        }
        validateReferences(companyId, fields);
        assertRuleCodeUnique(companyId, fields.ruleCode == null ? current.getRuleCode() : fields.ruleCode,
                current.getId());
        DormFeeRule patch = DormFeeSupport.copyRule(current);
        applyFields(patch, fields);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void changeStatus(Long companyId, Long id, DormFeeRuleStatusRequest request, String rawKey) {
        DormFeeRuleStatusRequest req = request == null ? new DormFeeRuleStatusRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormFeeSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long ruleId = ValueFormats.requireId(id, "收费标准ID");
        String targetStatus = DormFeeSupport.normalizeRequired(req.getStatus(),
                DormFeeConstants.RULE_STATUSES, "收费标准状态");
        String reason = DormFeeSupport.reasonOrDefault(req.getReason(),
                DormFeeConstants.DEFAULT_RULE_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ, DormFeeConstants.ACTION_STATUS_CHANGE,
                DormFeeSupport.str(resolvedCompanyId), DormFeeSupport.str(ruleId), targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormFeeRule current = requireAccessible(resolvedCompanyId, ruleId);
        String fromStatus = current.getStatus();
        if (targetStatus.equals(fromStatus)) {
            throw new ServiceException("收费标准当前已处于 " + targetStatus + " 状态，无需重复操作");
        }
        if (!DormFeeConstants.canRuleTransit(fromStatus, targetStatus)) {
            throw new ServiceException("收费标准状态不允许从 " + fromStatus + " 变更为 " + targetStatus);
        }
        txService.changeStatus(current, targetStatus, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部：校验与归一

    private Fields normalizeFields(DormFeeRuleUpsertRequest request) {
        Fields fields = new Fields();
        fields.ruleCode = DormFeeSupport.requireText(request.getRuleCode(), "收费规则编码",
                DormFeeConstants.RULE_CODE_MAX_LEN);
        fields.ruleName = DormFeeSupport.requireText(request.getRuleName(), "收费规则名称",
                DormFeeConstants.RULE_NAME_MAX_LEN);
        fields.feeType = DormFeeSupport.normalizeRequired(request.getFeeType(),
                DormFeeConstants.FEE_TYPES, "收费类型");
        fields.buildingId = DormFeeSupport.optionalId(request.getBuildingId(), "楼栋ID");
        fields.roomTypeId = DormFeeSupport.optionalId(request.getRoomTypeId(), "房间类型ID");
        fields.roomId = DormFeeSupport.optionalId(request.getRoomId(), "房间ID");
        fields.chargeMethod = DormFeeSupport.normalizeRequired(request.getChargeMethod(),
                DormFeeConstants.CHARGE_METHODS, "计费方式");
        fields.unitPrice = DormFeeSupport.requireAmount(request.getUnitPrice(), "收费单价");
        fields.unitCode = DormFeeSupport.textOrNull(request.getUnitCode(),
                DormFeeConstants.UNIT_CODE_MAX_LEN, "计量单位编码");
        fields.currencyCode = DormFeeSupport.requireCurrency(request.getCurrencyCode());
        fields.effectiveFrom = request.getEffectiveFrom();
        if (fields.effectiveFrom == null) {
            throw new ServiceException("生效开始日期不能为空");
        }
        fields.effectiveTo = request.getEffectiveTo();
        validateDateRange(fields.effectiveFrom, fields.effectiveTo);
        fields.remark = DormFeeSupport.textOrNull(request.getRemark(),
                DormFeeConstants.REMARK_MAX_LEN, "备注");
        return fields;
    }

    private static void validateDateRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && to.isBefore(from)) {
            throw new ServiceException("生效结束日期不能早于生效开始日期");
        }
    }

    private void validateReferences(Long companyId, Fields fields) {
        if (fields.buildingId != null) {
            DormBuilding building = buildingMapper.selectById(fields.buildingId);
            if (building == null || !companyId.equals(building.getCompanyId())) {
                throw new ServiceException("所属楼栋不存在或无权访问");
            }
        }
        if (fields.roomTypeId != null) {
            DormType type = typeMapper.selectById(fields.roomTypeId);
            if (type == null || !companyId.equals(type.getCompanyId())) {
                throw new ServiceException("房间类型不存在或无权访问");
            }
        }
        if (fields.roomId != null) {
            DormRoom room = roomMapper.selectById(fields.roomId);
            if (room == null || !companyId.equals(room.getCompanyId())) {
                throw new ServiceException("所属房间不存在或无权访问");
            }
            if (fields.buildingId != null && !fields.buildingId.equals(room.getBuildingId())) {
                throw new ServiceException("所属房间与所属楼栋不一致");
            }
            if (fields.roomTypeId != null && !fields.roomTypeId.equals(room.getRoomTypeId())) {
                throw new ServiceException("所属房间与房间类型不一致");
            }
        }
    }

    private void assertRuleCodeUnique(Long companyId, String ruleCode, Long excludeId) {
        var wrapper = Wrappers.<DormFeeRule>lambdaQuery()
                .eq(DormFeeRule::getCompanyId, companyId)
                .eq(DormFeeRule::getRuleCode, ruleCode)
                .ne(excludeId != null, DormFeeRule::getId, excludeId);
        Long count = ruleMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("收费规则编码已存在：" + ruleCode);
        }
    }

    private DormFeeRule requireAccessible(Long companyId, Long id) {
        DormFeeRule rule = ruleMapper.selectById(id);
        if (rule == null || !companyId.equals(rule.getCompanyId())) {
            throw new ServiceException("收费标准不存在或无权访问");
        }
        return rule;
    }

    private static void applyFields(DormFeeRule rule, Fields fields) {
        rule.setRuleCode(fields.ruleCode);
        rule.setRuleName(fields.ruleName);
        rule.setFeeType(fields.feeType);
        rule.setBuildingId(fields.buildingId);
        rule.setRoomTypeId(fields.roomTypeId);
        rule.setRoomId(fields.roomId);
        rule.setChargeMethod(fields.chargeMethod);
        rule.setUnitPrice(fields.unitPrice);
        rule.setUnitCode(fields.unitCode);
        rule.setCurrencyCode(fields.currencyCode);
        rule.setEffectiveFrom(fields.effectiveFrom);
        rule.setEffectiveTo(fields.effectiveTo);
        rule.setRemark(fields.remark);
    }

    private static String fingerprint(String action, Long companyId, Long ruleId, Fields fields, String reason) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(DormFeeSupport.str(companyId));
        parts.add(DormFeeSupport.str(ruleId));
        parts.add(fields.ruleCode);
        parts.add(fields.ruleName);
        parts.add(fields.feeType);
        parts.add(DormFeeSupport.str(fields.buildingId));
        parts.add(DormFeeSupport.str(fields.roomTypeId));
        parts.add(DormFeeSupport.str(fields.roomId));
        parts.add(fields.chargeMethod);
        parts.add(DormFeeSupport.decimal(fields.unitPrice));
        parts.add(fields.unitCode);
        parts.add(fields.currencyCode);
        parts.add(DormFeeSupport.date(fields.effectiveFrom));
        parts.add(DormFeeSupport.date(fields.effectiveTo));
        parts.add(fields.remark);
        parts.add(reason);
        return RequestFingerprint.of(parts);
    }

    private DormFeeRuleVO toVO(DormFeeRule entity) {
        DormFeeRuleVO vo = new DormFeeRuleVO();
        vo.setId(ValueFormats.id(entity.getId()));
        vo.setCompanyId(ValueFormats.id(entity.getCompanyId()));
        vo.setRuleCode(entity.getRuleCode());
        vo.setRuleName(entity.getRuleName());
        vo.setFeeType(entity.getFeeType());
        vo.setBuildingId(ValueFormats.id(entity.getBuildingId()));
        vo.setRoomTypeId(ValueFormats.id(entity.getRoomTypeId()));
        vo.setRoomId(ValueFormats.id(entity.getRoomId()));
        vo.setChargeMethod(entity.getChargeMethod());
        vo.setUnitPrice(ValueFormats.decimal(entity.getUnitPrice()));
        vo.setUnitCode(entity.getUnitCode());
        vo.setCurrencyCode(entity.getCurrencyCode());
        vo.setEffectiveFrom(DormFeeSupport.date(entity.getEffectiveFrom()));
        vo.setEffectiveTo(DormFeeSupport.date(entity.getEffectiveTo()));
        vo.setStatus(entity.getStatus());
        vo.setRemark(entity.getRemark());
        vo.setCreatedBy(ValueFormats.id(entity.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(entity.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(entity.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String ruleCode;
        private String ruleName;
        private String feeType;
        private Long buildingId;
        private Long roomTypeId;
        private Long roomId;
        private String chargeMethod;
        private BigDecimal unitPrice;
        private String unitCode;
        private String currencyCode;
        private LocalDate effectiveFrom;
        private LocalDate effectiveTo;
        private String remark;
    }
}
