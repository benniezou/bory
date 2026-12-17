package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenDish;
import com.bory.gad.canteen.base.domain.CanteenDishCategory;
import com.bory.gad.canteen.base.dto.CanteenDishQuery;
import com.bory.gad.canteen.base.dto.CanteenDishUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.mapper.CanteenDishCategoryMapper;
import com.bory.gad.canteen.base.mapper.CanteenDishMapper;
import com.bory.gad.canteen.base.service.ICanteenDishService;
import com.bory.gad.canteen.base.vo.CanteenDishVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 员工餐厅菜品档案编排：菜品编码公司内唯一且不可修改；分类必须归属本公司且启用；
 * 营养信息必须为合法 JSON；状态 ACTIVE/INACTIVE 切换。
 */
@Service
public class CanteenDishServiceImpl implements ICanteenDishService {

    private static final String BIZ = CanteenBaseConstants.BIZ_DISH;

    private final CanteenDishTxService txService;

    private final CanteenDishMapper dishMapper;

    private final CanteenDishCategoryMapper categoryMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenDishServiceImpl(CanteenDishTxService txService, CanteenDishMapper dishMapper,
                                  CanteenDishCategoryMapper categoryMapper,
                                  IdempotencyGuard idempotencyGuard,
                                  CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.dishMapper = dishMapper;
        this.categoryMapper = categoryMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenDishVO> page(CanteenDishQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenSupport.pageNum(query.getPageNum());
        long pageSize = CanteenSupport.pageSize(query.getPageSize());
        Page<CanteenDish> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<CanteenDish>lambdaQuery()
                .eq(CanteenDish::getCompanyId, companyId)
                .eq(query.getCategoryId() != null, CanteenDish::getCategoryId, query.getCategoryId())
                .eq(StringUtils.hasText(query.getDishType()), CanteenDish::getDishType,
                        CanteenSupport.normalizeOptionalOrNull(query.getDishType(),
                                CanteenBaseConstants.DISH_TYPES, "菜品类型"))
                .eq(StringUtils.hasText(query.getStatus()), CanteenDish::getStatus,
                        CanteenSupport.normalizeOptionalOrNull(query.getStatus(),
                                CanteenBaseConstants.ACTIVE_INACTIVE_STATUSES, "菜品状态"))
                .orderByDesc(CanteenDish::getCreatedAt)
                .orderByDesc(CanteenDish::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenDish::getDishCode, keyword)
                    .or().like(CanteenDish::getDishName, keyword));
        }
        IPage<CanteenDish> source = dishMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenDishVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<CanteenDish> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenDishVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        Long dishId = ValueFormats.requireId(id, "菜品ID");
        return toVO(requireAccessible(resolvedCompanyId, dishId));
    }

    @Override
    public String create(CanteenDishUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        if (fields.dishCode == null) {
            throw new ServiceException("菜品编码不能为空");
        }
        String initialStatus = fields.status == null
                ? CanteenBaseConstants.STATUS_ACTIVE : fields.status;
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_CREATE, companyId, null, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireUniqueCode(companyId, fields.dishCode);
        validateCategory(companyId, fields.categoryId);
        CanteenDish dish = new CanteenDish();
        dish.setCompanyId(companyId);
        dish.setDishCode(fields.dishCode);
        applyFields(dish, fields);
        dish.setStatus(initialStatus);
        dish.setCreatedBy(operator.getOperatorId());
        String afterJson = CanteenSupport.dishSnapshot(dish);
        return String.valueOf(txService.create(dish, afterJson, reason, operator, key, fingerprint));
    }

    @Override
    public void update(CanteenDishUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long dishId = ValueFormats.requireId(request.getId(), "菜品ID");
        Fields fields = normalizeFields(request);
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_UPDATE, companyId, dishId, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenDish current = requireAccessible(companyId, dishId);
        if (fields.dishCode != null && !fields.dishCode.equals(current.getDishCode())) {
            throw new ServiceException("菜品编码不允许修改");
        }
        if (fields.status != null && !fields.status.equals(current.getStatus())) {
            throw new ServiceException("菜品状态请通过状态变更接口维护");
        }
        if (fields.categoryId != null && !fields.categoryId.equals(current.getCategoryId())) {
            validateCategory(companyId, fields.categoryId);
        }
        String beforeJson = CanteenSupport.dishSnapshot(current);
        CanteenDish after = CanteenSupport.copyDish(current);
        applyFields(after, fields);
        String afterJson = CanteenSupport.dishSnapshot(after);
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
        Long dishId = ValueFormats.requireId(id, "菜品ID");
        String targetStatus = CanteenSupport.normalizeRequired(
                CanteenSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                CanteenBaseConstants.ACTIVE_INACTIVE_STATUSES, "目标状态");
        String reason = CanteenSupport.reasonOrDefault(
                CanteenSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                CanteenBaseConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_STATUS,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(dishId), targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenDish current = requireAccessible(resolvedCompanyId, dishId);
        if (targetStatus.equals(current.getStatus())) {
            throw new ServiceException("菜品状态不能从 " + current.getStatus() + " 变更为 " + targetStatus);
        }
        if (!CanteenBaseConstants.canTransitActiveInactive(current.getStatus(), targetStatus)) {
            throw new ServiceException("菜品状态不允许从 " + current.getStatus()
                    + " 变更为 " + targetStatus);
        }
        String beforeJson = CanteenSupport.dishSnapshot(current);
        CanteenDish after = CanteenSupport.copyDish(current);
        after.setStatus(targetStatus);
        String afterJson = CanteenSupport.dishSnapshot(after);
        txService.transition(current, targetStatus, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private CanteenDish requireAccessible(Long companyId, Long dishId) {
        CanteenDish dish = dishMapper.selectById(dishId);
        if (dish == null || !companyId.equals(dish.getCompanyId())) {
            throw new ServiceException("菜品不存在或无权访问");
        }
        return dish;
    }

    private void requireUniqueCode(Long companyId, String dishCode) {
        Long count = dishMapper.selectCount(Wrappers.<CanteenDish>lambdaQuery()
                .eq(CanteenDish::getCompanyId, companyId)
                .eq(CanteenDish::getDishCode, dishCode));
        if (count != null && count > 0L) {
            throw new ServiceException("菜品编码已存在");
        }
    }

    private void validateCategory(Long companyId, Long categoryId) {
        if (categoryId == null) {
            return;
        }
        CanteenDishCategory category = categoryMapper.selectById(categoryId);
        if (category == null || !companyId.equals(category.getCompanyId())) {
            throw new ServiceException("菜品分类不存在或无权访问");
        }
        if (!CanteenBaseConstants.STATUS_ACTIVE.equals(category.getStatus())) {
            throw new ServiceException("菜品分类未启用");
        }
    }

    private static Fields normalizeFields(CanteenDishUpsertRequest request) {
        Fields fields = new Fields();
        fields.dishCode = ValueFormats.trimToNull(request.getDishCode(),
                CanteenBaseConstants.CODE_MAX_LEN, "菜品编码");
        fields.dishName = ValueFormats.requireText(request.getDishName(), "菜品名称",
                CanteenBaseConstants.NAME_MAX_LEN);
        CanteenSupport.checkOptionalId(request.getCategoryId(), "菜品分类ID");
        fields.categoryId = request.getCategoryId();
        String dishType = CanteenSupport.trimToNull(request.getDishType());
        fields.dishType = dishType == null ? CanteenBaseConstants.DISH_TYPE_NORMAL
                : CanteenSupport.normalizeRequired(dishType, CanteenBaseConstants.DISH_TYPES, "菜品类型");
        fields.specification = ValueFormats.trimToNull(request.getSpecification(),
                CanteenBaseConstants.SPECIFICATION_MAX_LEN, "规格");
        fields.unitCode = ValueFormats.trimToNull(request.getUnitCode(),
                CanteenBaseConstants.UNIT_CODE_MAX_LEN, "计量单位");
        fields.standardPrice = CanteenSupport.optionalNotNegative(request.getStandardPrice(), "标准售价");
        fields.costReference = CanteenSupport.optionalNotNegative(request.getCostReference(), "参考成本");
        fields.currencyCode = ValueFormats.trimToNull(request.getCurrencyCode(),
                CanteenBaseConstants.CURRENCY_CODE_MAX_LEN, "币种");
        fields.allergenInfo = ValueFormats.trimToNull(request.getAllergenInfo(),
                CanteenBaseConstants.ALLERGEN_MAX_LEN, "过敏原提示");
        fields.nutritionInfo = CanteenSupport.normalizeJsonOrNull(request.getNutritionInfo(), "营养信息");
        CanteenSupport.checkOptionalId(request.getImageFileRelationId(), "菜品图片附件关系ID");
        fields.imageFileRelationId = request.getImageFileRelationId();
        fields.status = CanteenSupport.normalizeOptionalOrNull(request.getStatus(),
                CanteenBaseConstants.ACTIVE_INACTIVE_STATUSES, "菜品状态");
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                CanteenBaseConstants.REMARK_LONG_MAX_LEN, "备注");
        return fields;
    }

    private static void applyFields(CanteenDish dish, Fields fields) {
        dish.setDishName(fields.dishName);
        dish.setCategoryId(fields.categoryId);
        dish.setDishType(fields.dishType);
        dish.setSpecification(fields.specification);
        dish.setUnitCode(fields.unitCode);
        dish.setStandardPrice(fields.standardPrice);
        dish.setCostReference(fields.costReference);
        dish.setCurrencyCode(fields.currencyCode);
        dish.setAllergenInfo(fields.allergenInfo);
        dish.setNutritionInfo(fields.nutritionInfo);
        dish.setImageFileRelationId(fields.imageFileRelationId);
        dish.setRemark(fields.remark);
    }

    private static String fingerprint(String action, Long companyId, Long dishId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, CanteenSupport.str(companyId),
                CanteenSupport.str(dishId), fields.dishCode, fields.dishName,
                CanteenSupport.str(fields.categoryId), fields.dishType, fields.specification,
                fields.unitCode, CanteenSupport.decimal(fields.standardPrice),
                CanteenSupport.decimal(fields.costReference), fields.currencyCode,
                fields.allergenInfo, fields.nutritionInfo,
                CanteenSupport.str(fields.imageFileRelationId), fields.status, fields.remark, reason));
    }

    private CanteenDishVO toVO(CanteenDish dish) {
        CanteenDishVO vo = new CanteenDishVO();
        vo.setId(ValueFormats.id(dish.getId()));
        vo.setCompanyId(ValueFormats.id(dish.getCompanyId()));
        vo.setDishCode(dish.getDishCode());
        vo.setDishName(dish.getDishName());
        vo.setCategoryId(ValueFormats.id(dish.getCategoryId()));
        vo.setDishType(dish.getDishType());
        vo.setSpecification(dish.getSpecification());
        vo.setUnitCode(dish.getUnitCode());
        vo.setStandardPrice(CanteenSupport.decimal(dish.getStandardPrice()));
        vo.setCostReference(CanteenSupport.decimal(dish.getCostReference()));
        vo.setCurrencyCode(dish.getCurrencyCode());
        vo.setAllergenInfo(dish.getAllergenInfo());
        vo.setNutritionInfo(dish.getNutritionInfo());
        vo.setImageFileRelationId(ValueFormats.id(dish.getImageFileRelationId()));
        vo.setStatus(dish.getStatus());
        vo.setRemark(dish.getRemark());
        vo.setCreatedBy(ValueFormats.id(dish.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(dish.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(dish.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String dishCode;
        private String dishName;
        private Long categoryId;
        private String dishType;
        private String specification;
        private String unitCode;
        private BigDecimal standardPrice;
        private BigDecimal costReference;
        private String currencyCode;
        private String allergenInfo;
        private String nutritionInfo;
        private Long imageFileRelationId;
        private String status;
        private String remark;
    }
}
