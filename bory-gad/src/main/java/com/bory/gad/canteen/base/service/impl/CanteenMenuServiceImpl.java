package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenMenu;
import com.bory.gad.canteen.base.domain.CanteenMenuLine;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenMenuQuery;
import com.bory.gad.canteen.base.dto.CanteenMenuUpsertRequest;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMenuLineMapper;
import com.bory.gad.canteen.base.mapper.CanteenMenuMapper;
import com.bory.gad.canteen.base.service.ICanteenMenuService;
import com.bory.gad.canteen.base.vo.CanteenMenuVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 员工餐厅菜单编排：菜单编码公司内唯一且不可修改；新建固定 DRAFT，仅草稿可修改；
 * 发布需至少一条明细并保留版本快照，PUBLISHED 可失效/作废，EXPIRED/CANCELLED 终态。
 */
@Service
public class CanteenMenuServiceImpl implements ICanteenMenuService {

    private static final String BIZ = CanteenBaseConstants.BIZ_MENU;

    private final CanteenMenuTxService txService;

    private final CanteenMenuMapper menuMapper;

    private final CanteenMenuLineMapper menuLineMapper;

    private final CanteenMapper canteenMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenMenuServiceImpl(CanteenMenuTxService txService, CanteenMenuMapper menuMapper,
                                  CanteenMenuLineMapper menuLineMapper, CanteenMapper canteenMapper,
                                  IdempotencyGuard idempotencyGuard,
                                  CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.menuMapper = menuMapper;
        this.menuLineMapper = menuLineMapper;
        this.canteenMapper = canteenMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenMenuVO> page(CanteenMenuQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenSupport.pageNum(query.getPageNum());
        long pageSize = CanteenSupport.pageSize(query.getPageSize());
        Page<CanteenMenu> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<CanteenMenu>lambdaQuery()
                .eq(CanteenMenu::getCompanyId, companyId)
                .eq(query.getCanteenId() != null, CanteenMenu::getCanteenId, query.getCanteenId())
                .eq(StringUtils.hasText(query.getMenuType()), CanteenMenu::getMenuType,
                        CanteenSupport.normalizeOptionalOrNull(query.getMenuType(),
                                CanteenBaseConstants.MENU_TYPES, "菜单类型"))
                .eq(StringUtils.hasText(query.getStatus()), CanteenMenu::getStatus,
                        CanteenSupport.normalizeOptionalOrNull(query.getStatus(),
                                CanteenBaseConstants.MENU_STATUSES, "菜单状态"))
                .orderByDesc(CanteenMenu::getCreatedAt)
                .orderByDesc(CanteenMenu::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenMenu::getMenuCode, keyword)
                    .or().like(CanteenMenu::getMenuName, keyword));
        }
        IPage<CanteenMenu> source = menuMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenMenuVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<CanteenMenu> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenMenuVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        Long menuId = ValueFormats.requireId(id, "菜单ID");
        return toVO(requireAccessible(resolvedCompanyId, menuId));
    }

    @Override
    public String create(CanteenMenuUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        if (fields.menuCode == null) {
            throw new ServiceException("菜单编码不能为空");
        }
        if (fields.status != null
                && !CanteenBaseConstants.MENU_STATUS_DRAFT.equals(fields.status)) {
            throw new ServiceException("新建菜单状态仅支持 DRAFT");
        }
        Long canteenId = ValueFormats.requireId(fields.canteenId, "餐厅ID");
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_CREATE, companyId, null, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireCanteen(companyId, canteenId);
        requireUniqueCode(companyId, fields.menuCode);
        CanteenMenu menu = new CanteenMenu();
        menu.setCompanyId(companyId);
        menu.setCanteenId(canteenId);
        menu.setMenuCode(fields.menuCode);
        applyFields(menu, fields);
        menu.setStatus(CanteenBaseConstants.MENU_STATUS_DRAFT);
        menu.setCreatedBy(operator.getOperatorId());
        String afterJson = CanteenSupport.menuSnapshot(menu);
        return String.valueOf(txService.create(menu, afterJson, reason, operator, key, fingerprint));
    }

    @Override
    public void update(CanteenMenuUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long menuId = ValueFormats.requireId(request.getId(), "菜单ID");
        Fields fields = normalizeFields(request);
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_UPDATE, companyId, menuId, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenMenu current = requireAccessible(companyId, menuId);
        if (!CanteenBaseConstants.MENU_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿菜单允许修改");
        }
        if (fields.menuCode != null && !fields.menuCode.equals(current.getMenuCode())) {
            throw new ServiceException("菜单编码不允许修改");
        }
        if (request.getCanteenId() != null && !request.getCanteenId().equals(current.getCanteenId())) {
            throw new ServiceException("菜单所属餐厅不允许修改");
        }
        if (fields.status != null && !fields.status.equals(current.getStatus())) {
            throw new ServiceException("菜单状态请通过状态变更接口维护");
        }
        String beforeJson = CanteenSupport.menuSnapshot(current);
        CanteenMenu after = CanteenSupport.copyMenu(current);
        applyFields(after, fields);
        String afterJson = CanteenSupport.menuSnapshot(after);
        txService.update(current, after, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    @Override
    public void publish(Long companyId, Long id, CanteenActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long menuId = ValueFormats.requireId(id, "菜单ID");
        String rawReason = request == null ? null
                : CanteenSupport.firstNonBlank(request.getReason(), request.getChangeReason());
        String reason = CanteenSupport.reasonOrDefault(rawReason,
                CanteenBaseConstants.DEFAULT_MENU_PUBLISH_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_PUBLISH,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(menuId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenMenu current = requireAccessible(resolvedCompanyId, menuId);
        checkTransition(current.getStatus(), CanteenBaseConstants.MENU_STATUS_PUBLISHED, "菜单状态");
        List<CanteenMenuLine> lines = menuLineMapper.selectList(Wrappers.<CanteenMenuLine>lambdaQuery()
                .eq(CanteenMenuLine::getMenuId, menuId)
                .orderByAsc(CanteenMenuLine::getSortOrder)
                .orderByAsc(CanteenMenuLine::getId));
        if (lines == null || lines.isEmpty()) {
            throw new ServiceException("菜单至少需要一条明细才能发布");
        }
        String beforeJson = CanteenSupport.menuSnapshot(current);
        CanteenMenu after = CanteenSupport.copyMenu(current);
        after.setStatus(CanteenBaseConstants.MENU_STATUS_PUBLISHED);
        after.setPublishedBy(operator.getOperatorId());
        after.setPublishedAt(LocalDateTime.now());
        String afterJson = CanteenSupport.menuPublishSnapshot(after, lines);
        txService.transition(current, CanteenBaseConstants.MENU_STATUS_PUBLISHED,
                operator.getOperatorId(), CanteenBaseConstants.HISTORY_CHANGE_PUBLISH,
                CanteenBaseConstants.ACTION_PUBLISH, beforeJson, afterJson, reason, operator, key,
                fingerprint);
    }

    @Override
    public void expire(Long companyId, Long id, CanteenActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long menuId = ValueFormats.requireId(id, "菜单ID");
        String rawReason = request == null ? null
                : CanteenSupport.firstNonBlank(request.getReason(), request.getChangeReason());
        String reason = CanteenSupport.reasonOrDefault(rawReason,
                CanteenBaseConstants.DEFAULT_MENU_EXPIRE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_EXPIRE,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(menuId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenMenu current = requireAccessible(resolvedCompanyId, menuId);
        checkTransition(current.getStatus(), CanteenBaseConstants.MENU_STATUS_EXPIRED, "菜单状态");
        String beforeJson = CanteenSupport.menuSnapshot(current);
        CanteenMenu after = CanteenSupport.copyMenu(current);
        after.setStatus(CanteenBaseConstants.MENU_STATUS_EXPIRED);
        String afterJson = CanteenSupport.menuSnapshot(after);
        txService.transition(current, CanteenBaseConstants.MENU_STATUS_EXPIRED, null,
                CanteenBaseConstants.HISTORY_CHANGE_STATUS, CanteenBaseConstants.ACTION_EXPIRE,
                beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, CanteenActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long menuId = ValueFormats.requireId(id, "菜单ID");
        String rawReason = request == null ? null
                : CanteenSupport.firstNonBlank(request.getReason(), request.getChangeReason());
        String reason = ValueFormats.requireText(rawReason, "取消原因",
                CanteenBaseConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_CANCEL,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(menuId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenMenu current = requireAccessible(resolvedCompanyId, menuId);
        checkTransition(current.getStatus(), CanteenBaseConstants.MENU_STATUS_CANCELLED, "菜单状态");
        String beforeJson = CanteenSupport.menuSnapshot(current);
        CanteenMenu after = CanteenSupport.copyMenu(current);
        after.setStatus(CanteenBaseConstants.MENU_STATUS_CANCELLED);
        String afterJson = CanteenSupport.menuSnapshot(after);
        txService.transition(current, CanteenBaseConstants.MENU_STATUS_CANCELLED, null,
                CanteenBaseConstants.HISTORY_CHANGE_CANCEL, CanteenBaseConstants.ACTION_CANCEL,
                beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private CanteenMenu requireAccessible(Long companyId, Long menuId) {
        CanteenMenu menu = menuMapper.selectById(menuId);
        if (menu == null || !companyId.equals(menu.getCompanyId())) {
            throw new ServiceException("菜单不存在或无权访问");
        }
        return menu;
    }

    private Canteen requireCanteen(Long companyId, Long canteenId) {
        Canteen canteen = canteenMapper.selectById(canteenId);
        if (canteen == null || !companyId.equals(canteen.getCompanyId())) {
            throw new ServiceException("餐厅不存在或无权访问");
        }
        return canteen;
    }

    private void requireUniqueCode(Long companyId, String menuCode) {
        Long count = menuMapper.selectCount(Wrappers.<CanteenMenu>lambdaQuery()
                .eq(CanteenMenu::getCompanyId, companyId)
                .eq(CanteenMenu::getMenuCode, menuCode));
        if (count != null && count > 0L) {
            throw new ServiceException("菜单编码已存在");
        }
    }

    private static void checkTransition(String currentStatus, String targetStatus, String label) {
        if (targetStatus.equals(currentStatus)) {
            throw new ServiceException(label + "不能从 " + currentStatus + " 变更为 " + targetStatus);
        }
        if (!CanteenBaseConstants.canTransitMenuStatus(currentStatus, targetStatus)) {
            throw new ServiceException(label + "不允许从 " + currentStatus + " 变更为 " + targetStatus);
        }
    }

    private static Fields normalizeFields(CanteenMenuUpsertRequest request) {
        Fields fields = new Fields();
        fields.menuCode = ValueFormats.trimToNull(request.getMenuCode(),
                CanteenBaseConstants.CODE_MAX_LEN, "菜单编码");
        fields.menuName = ValueFormats.requireText(request.getMenuName(), "菜单名称",
                CanteenBaseConstants.NAME_MAX_LEN);
        CanteenSupport.checkOptionalId(request.getCanteenId(), "餐厅ID");
        fields.canteenId = request.getCanteenId();
        String menuType = CanteenSupport.trimToNull(request.getMenuType());
        fields.menuType = menuType == null ? CanteenBaseConstants.MENU_TYPE_DAILY
                : CanteenSupport.normalizeRequired(menuType, CanteenBaseConstants.MENU_TYPES, "菜单类型");
        if (request.getEffectiveFrom() == null) {
            throw new ServiceException("生效开始日期不能为空");
        }
        fields.effectiveFrom = request.getEffectiveFrom();
        fields.effectiveTo = request.getEffectiveTo();
        if (fields.effectiveTo != null && fields.effectiveTo.isBefore(fields.effectiveFrom)) {
            throw new ServiceException("生效结束日期不能早于生效开始日期");
        }
        fields.status = CanteenSupport.normalizeOptionalOrNull(request.getStatus(),
                CanteenBaseConstants.MENU_STATUSES, "菜单状态");
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                CanteenBaseConstants.REMARK_LONG_MAX_LEN, "备注");
        return fields;
    }

    private static void applyFields(CanteenMenu menu, Fields fields) {
        menu.setMenuName(fields.menuName);
        menu.setMenuType(fields.menuType);
        menu.setEffectiveFrom(fields.effectiveFrom);
        menu.setEffectiveTo(fields.effectiveTo);
        menu.setRemark(fields.remark);
    }

    private static String fingerprint(String action, Long companyId, Long menuId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, CanteenSupport.str(companyId),
                CanteenSupport.str(menuId), CanteenSupport.str(fields.canteenId), fields.menuCode,
                fields.menuName, fields.menuType, CanteenSupport.date(fields.effectiveFrom),
                CanteenSupport.date(fields.effectiveTo), fields.status, fields.remark, reason));
    }

    private CanteenMenuVO toVO(CanteenMenu menu) {
        CanteenMenuVO vo = new CanteenMenuVO();
        vo.setId(ValueFormats.id(menu.getId()));
        vo.setCompanyId(ValueFormats.id(menu.getCompanyId()));
        vo.setCanteenId(ValueFormats.id(menu.getCanteenId()));
        vo.setMenuCode(menu.getMenuCode());
        vo.setMenuName(menu.getMenuName());
        vo.setMenuType(menu.getMenuType());
        vo.setEffectiveFrom(CanteenSupport.date(menu.getEffectiveFrom()));
        vo.setEffectiveTo(CanteenSupport.date(menu.getEffectiveTo()));
        vo.setStatus(menu.getStatus());
        vo.setPublishedBy(ValueFormats.id(menu.getPublishedBy()));
        vo.setPublishedAt(ValueFormats.dateTime(menu.getPublishedAt()));
        vo.setRemark(menu.getRemark());
        vo.setCreatedBy(ValueFormats.id(menu.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(menu.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(menu.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long canteenId;
        private String menuCode;
        private String menuName;
        private String menuType;
        private LocalDate effectiveFrom;
        private LocalDate effectiveTo;
        private String status;
        private String remark;
    }
}
