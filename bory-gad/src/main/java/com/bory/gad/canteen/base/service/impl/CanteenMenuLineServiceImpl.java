package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenDish;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.domain.CanteenMenu;
import com.bory.gad.canteen.base.domain.CanteenMenuLine;
import com.bory.gad.canteen.base.dto.CanteenMenuLineQuery;
import com.bory.gad.canteen.base.dto.CanteenMenuLineUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.mapper.CanteenDishMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.base.mapper.CanteenMenuLineMapper;
import com.bory.gad.canteen.base.mapper.CanteenMenuMapper;
import com.bory.gad.canteen.base.service.ICanteenMenuLineService;
import com.bory.gad.canteen.base.vo.CanteenMenuLineVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 员工餐厅菜单明细编排：仅草稿菜单可新增/修改明细；餐次/菜品须归属本公司且与菜单餐厅一致，
 * 供餐日期须落在菜单生效区间内；同一菜单同餐次同日期菜品唯一；数量/价格非负且可供应不超计划。
 */
@Service
public class CanteenMenuLineServiceImpl implements ICanteenMenuLineService {

    private static final String BIZ = CanteenBaseConstants.BIZ_MENU_LINE;

    private final CanteenMenuLineTxService txService;

    private final CanteenMenuLineMapper lineMapper;

    private final CanteenMenuMapper menuMapper;

    private final CanteenMealPeriodMapper mealPeriodMapper;

    private final CanteenDishMapper dishMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenMenuLineServiceImpl(CanteenMenuLineTxService txService,
                                      CanteenMenuLineMapper lineMapper, CanteenMenuMapper menuMapper,
                                      CanteenMealPeriodMapper mealPeriodMapper,
                                      CanteenDishMapper dishMapper, IdempotencyGuard idempotencyGuard,
                                      CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.lineMapper = lineMapper;
        this.menuMapper = menuMapper;
        this.mealPeriodMapper = mealPeriodMapper;
        this.dishMapper = dishMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenMenuLineVO> page(CanteenMenuLineQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenSupport.requireCompany(query.getCompanyId());
        Long menuId = ValueFormats.requireId(query.getMenuId(), "菜单ID");
        requireMenu(companyId, menuId);
        long pageNum = CanteenSupport.pageNum(query.getPageNum());
        long pageSize = CanteenSupport.pageSize(query.getPageSize());
        Page<CanteenMenuLine> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<CanteenMenuLine>lambdaQuery()
                .eq(CanteenMenuLine::getMenuId, menuId)
                .eq(query.getCanteenId() != null, CanteenMenuLine::getCanteenId, query.getCanteenId())
                .eq(query.getMealPeriodId() != null, CanteenMenuLine::getMealPeriodId,
                        query.getMealPeriodId())
                .eq(query.getDishId() != null, CanteenMenuLine::getDishId, query.getDishId())
                .eq(query.getServiceDate() != null, CanteenMenuLine::getServiceDate,
                        query.getServiceDate())
                .eq(query.getLineStatus() != null && !query.getLineStatus().isBlank(),
                        CanteenMenuLine::getLineStatus,
                        CanteenSupport.normalizeOptionalOrNull(query.getLineStatus(),
                                CanteenBaseConstants.LINE_STATUSES, "明细状态"))
                .orderByAsc(CanteenMenuLine::getSortOrder)
                .orderByDesc(CanteenMenuLine::getId);
        IPage<CanteenMenuLine> source = lineMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenMenuLineVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<CanteenMenuLine> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenMenuLineVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        Long lineId = ValueFormats.requireId(id, "明细ID");
        return toVO(requireAccessible(resolvedCompanyId, lineId));
    }

    @Override
    public String create(CanteenMenuLineUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long menuId = ValueFormats.requireId(request.getMenuId(), "菜单ID");
        Fields fields = normalizeFields(request);
        if (fields.lineStatus != null
                && !CanteenBaseConstants.LINE_STATUS_PLANNED.equals(fields.lineStatus)) {
            throw new ServiceException("新建明细状态仅支持 PLANNED");
        }
        checkQuantity(fields.plannedQuantity, fields.availableQuantity);
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_CREATE, companyId, menuId, null,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        CanteenMenu menu = requireMenu(companyId, menuId);
        requireDraftMenu(menu);
        requireMealPeriod(companyId, fields.mealPeriodId, menu.getCanteenId());
        requireActiveDish(companyId, fields.dishId);
        checkServiceDate(menu, fields.serviceDate);
        requireUniqueLine(menuId, fields.mealPeriodId, fields.serviceDate, fields.dishId, null);
        CanteenMenuLine line = new CanteenMenuLine();
        line.setMenuId(menuId);
        line.setCanteenId(menu.getCanteenId());
        line.setMealPeriodId(fields.mealPeriodId);
        line.setDishId(fields.dishId);
        line.setServiceDate(fields.serviceDate);
        line.setPlannedQuantity(fields.plannedQuantity);
        line.setSalePrice(fields.salePrice);
        line.setCurrencyCode(fields.currencyCode);
        line.setAvailableQuantity(fields.availableQuantity);
        line.setSoldQuantity(BigDecimal.ZERO);
        line.setLineStatus(CanteenBaseConstants.LINE_STATUS_PLANNED);
        line.setSortOrder(fields.sortOrder);
        line.setRemark(fields.remark);
        String afterJson = CanteenSupport.menuLineSnapshot(line);
        return String.valueOf(txService.create(companyId, line, afterJson, reason, operator, key,
                fingerprint));
    }

    @Override
    public void update(CanteenMenuLineUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long lineId = ValueFormats.requireId(request.getId(), "明细ID");
        Fields fields = normalizeFields(request);
        checkQuantity(fields.plannedQuantity, fields.availableQuantity);
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        CanteenMenuLine current = requireAccessible(companyId, lineId);
        Long menuId = current.getMenuId();
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_UPDATE, companyId, menuId, lineId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenMenu menu = requireMenu(companyId, menuId);
        requireDraftMenu(menu);
        if (request.getMenuId() != null && !request.getMenuId().equals(menuId)) {
            throw new ServiceException("明细所属菜单不允许修改");
        }
        if (fields.lineStatus != null && !fields.lineStatus.equals(current.getLineStatus())) {
            throw new ServiceException("明细状态请通过状态变更接口维护");
        }
        requireMealPeriod(companyId, fields.mealPeriodId, menu.getCanteenId());
        requireActiveDish(companyId, fields.dishId);
        checkServiceDate(menu, fields.serviceDate);
        requireUniqueLine(menuId, fields.mealPeriodId, fields.serviceDate, fields.dishId, lineId);
        String beforeJson = CanteenSupport.menuLineSnapshot(current);
        CanteenMenuLine after = CanteenSupport.copyMenuLine(current);
        applyFields(after, fields);
        String afterJson = CanteenSupport.menuLineSnapshot(after);
        txService.update(companyId, current, after, beforeJson, afterJson, reason, operator, key,
                fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long lineId = ValueFormats.requireId(id, "明细ID");
        String targetStatus = CanteenSupport.normalizeRequired(
                CanteenSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                CanteenBaseConstants.LINE_STATUSES, "目标状态");
        String reason = CanteenSupport.reasonOrDefault(
                CanteenSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                CanteenBaseConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        CanteenMenuLine current = requireAccessible(resolvedCompanyId, lineId);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_STATUS,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(lineId), targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenMenu menu = requireMenu(resolvedCompanyId, current.getMenuId());
        if (CanteenBaseConstants.MENU_STATUS_EXPIRED.equals(menu.getStatus())
                || CanteenBaseConstants.MENU_STATUS_CANCELLED.equals(menu.getStatus())) {
            throw new ServiceException("仅草稿或已发布菜单可变更明细状态");
        }
        if (targetStatus.equals(current.getLineStatus())) {
            throw new ServiceException("明细状态不能从 " + current.getLineStatus()
                    + " 变更为 " + targetStatus);
        }
        if (!CanteenBaseConstants.canTransitLineStatus(current.getLineStatus(), targetStatus)) {
            throw new ServiceException("明细状态不允许从 " + current.getLineStatus()
                    + " 变更为 " + targetStatus);
        }
        String beforeJson = CanteenSupport.menuLineSnapshot(current);
        CanteenMenuLine after = CanteenSupport.copyMenuLine(current);
        after.setLineStatus(targetStatus);
        String afterJson = CanteenSupport.menuLineSnapshot(after);
        String changeType = CanteenBaseConstants.LINE_STATUS_CANCELLED.equals(targetStatus)
                ? CanteenBaseConstants.HISTORY_CHANGE_CANCEL
                : CanteenBaseConstants.HISTORY_CHANGE_STATUS;
        txService.transition(resolvedCompanyId, current, targetStatus, changeType, beforeJson,
                afterJson, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private CanteenMenu requireMenu(Long companyId, Long menuId) {
        CanteenMenu menu = menuMapper.selectById(menuId);
        if (menu == null || !companyId.equals(menu.getCompanyId())) {
            throw new ServiceException("菜单不存在或无权访问");
        }
        return menu;
    }

    private static void requireDraftMenu(CanteenMenu menu) {
        if (!CanteenBaseConstants.MENU_STATUS_DRAFT.equals(menu.getStatus())) {
            throw new ServiceException("仅草稿菜单可维护明细");
        }
    }

    private CanteenMenuLine requireAccessible(Long companyId, Long lineId) {
        CanteenMenuLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new ServiceException("菜单明细不存在或无权访问");
        }
        CanteenMenu menu = menuMapper.selectById(line.getMenuId());
        if (menu == null || !companyId.equals(menu.getCompanyId())) {
            throw new ServiceException("菜单明细不存在或无权访问");
        }
        return line;
    }

    private CanteenMealPeriod requireMealPeriod(Long companyId, Long mealPeriodId, Long canteenId) {
        CanteenMealPeriod period = mealPeriodMapper.selectById(mealPeriodId);
        if (period == null || !companyId.equals(period.getCompanyId())) {
            throw new ServiceException("餐次不存在或无权访问");
        }
        if (!period.getCanteenId().equals(canteenId)) {
            throw new ServiceException("餐次与菜单餐厅不一致");
        }
        return period;
    }

    private CanteenDish requireActiveDish(Long companyId, Long dishId) {
        CanteenDish dish = dishMapper.selectById(dishId);
        if (dish == null || !companyId.equals(dish.getCompanyId())) {
            throw new ServiceException("菜品不存在或无权访问");
        }
        if (!CanteenBaseConstants.STATUS_ACTIVE.equals(dish.getStatus())) {
            throw new ServiceException("菜品未启用");
        }
        return dish;
    }

    private static void checkServiceDate(CanteenMenu menu, LocalDate serviceDate) {
        if (serviceDate == null) {
            throw new ServiceException("供餐日期不能为空");
        }
        boolean before = menu.getEffectiveFrom() != null && serviceDate.isBefore(menu.getEffectiveFrom());
        boolean after = menu.getEffectiveTo() != null && serviceDate.isAfter(menu.getEffectiveTo());
        if (before || after) {
            throw new ServiceException("供餐日期不在菜单生效日期范围内");
        }
    }

    private void requireUniqueLine(Long menuId, Long mealPeriodId, LocalDate serviceDate, Long dishId,
                                   Long excludeLineId) {
        Long count = lineMapper.selectCount(Wrappers.<CanteenMenuLine>lambdaQuery()
                .eq(CanteenMenuLine::getMenuId, menuId)
                .eq(CanteenMenuLine::getMealPeriodId, mealPeriodId)
                .eq(CanteenMenuLine::getServiceDate, serviceDate)
                .eq(CanteenMenuLine::getDishId, dishId)
                .ne(excludeLineId != null, CanteenMenuLine::getId, excludeLineId));
        if (count != null && count > 0L) {
            throw new ServiceException("同一菜单同餐次同日期菜品明细已存在");
        }
    }

    private static void checkQuantity(BigDecimal plannedQuantity, BigDecimal availableQuantity) {
        if (plannedQuantity != null && availableQuantity != null
                && availableQuantity.compareTo(plannedQuantity) > 0) {
            throw new ServiceException("可供应数量不能超过计划供应数量");
        }
    }

    private static Fields normalizeFields(CanteenMenuLineUpsertRequest request) {
        Fields fields = new Fields();
        fields.mealPeriodId = ValueFormats.requireId(request.getMealPeriodId(), "餐次ID");
        fields.dishId = ValueFormats.requireId(request.getDishId(), "菜品ID");
        if (request.getServiceDate() == null) {
            throw new ServiceException("供餐日期不能为空");
        }
        fields.serviceDate = request.getServiceDate();
        fields.plannedQuantity = CanteenSupport.optionalNotNegative(request.getPlannedQuantity(),
                "计划供应数量");
        fields.salePrice = CanteenSupport.optionalNotNegative(request.getSalePrice(), "销售价格");
        fields.currencyCode = ValueFormats.trimToNull(request.getCurrencyCode(),
                CanteenBaseConstants.CURRENCY_CODE_MAX_LEN, "币种");
        fields.availableQuantity = CanteenSupport.optionalNotNegative(request.getAvailableQuantity(),
                "可供应数量");
        fields.lineStatus = CanteenSupport.normalizeOptionalOrNull(request.getLineStatus(),
                CanteenBaseConstants.LINE_STATUSES, "明细状态");
        fields.sortOrder = CanteenSupport.integerNotNegative(request.getSortOrder(), 0, "排序号");
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                CanteenBaseConstants.REMARK_SHORT_MAX_LEN, "备注");
        return fields;
    }

    private static void applyFields(CanteenMenuLine line, Fields fields) {
        line.setMealPeriodId(fields.mealPeriodId);
        line.setDishId(fields.dishId);
        line.setServiceDate(fields.serviceDate);
        line.setPlannedQuantity(fields.plannedQuantity);
        line.setSalePrice(fields.salePrice);
        line.setCurrencyCode(fields.currencyCode);
        line.setAvailableQuantity(fields.availableQuantity);
        line.setSortOrder(fields.sortOrder);
        line.setRemark(fields.remark);
    }

    private static String fingerprint(String action, Long companyId, Long menuId, Long lineId,
                                      Fields fields, String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, CanteenSupport.str(companyId),
                CanteenSupport.str(menuId), CanteenSupport.str(lineId),
                CanteenSupport.str(fields.mealPeriodId), CanteenSupport.str(fields.dishId),
                CanteenSupport.date(fields.serviceDate),
                CanteenSupport.decimal(fields.plannedQuantity),
                CanteenSupport.decimal(fields.salePrice), fields.currencyCode,
                CanteenSupport.decimal(fields.availableQuantity), fields.lineStatus,
                CanteenSupport.str(fields.sortOrder), fields.remark, reason));
    }

    private CanteenMenuLineVO toVO(CanteenMenuLine line) {
        CanteenMenuLineVO vo = new CanteenMenuLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setMenuId(ValueFormats.id(line.getMenuId()));
        vo.setCanteenId(ValueFormats.id(line.getCanteenId()));
        vo.setMealPeriodId(ValueFormats.id(line.getMealPeriodId()));
        vo.setDishId(ValueFormats.id(line.getDishId()));
        vo.setServiceDate(CanteenSupport.date(line.getServiceDate()));
        vo.setPlannedQuantity(CanteenSupport.decimal(line.getPlannedQuantity()));
        vo.setSalePrice(CanteenSupport.decimal(line.getSalePrice()));
        vo.setCurrencyCode(line.getCurrencyCode());
        vo.setAvailableQuantity(CanteenSupport.decimal(line.getAvailableQuantity()));
        vo.setSoldQuantity(CanteenSupport.decimal(line.getSoldQuantity()));
        vo.setLineStatus(line.getLineStatus());
        vo.setSortOrder(line.getSortOrder());
        vo.setRemark(line.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(line.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(line.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long mealPeriodId;
        private Long dishId;
        private LocalDate serviceDate;
        private BigDecimal plannedQuantity;
        private BigDecimal salePrice;
        private String currencyCode;
        private BigDecimal availableQuantity;
        private String lineStatus;
        private Integer sortOrder;
        private String remark;
    }
}
