package com.bory.gad.purchase.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.gad.purchase.constants.ItemRules;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.dto.ItemQuery;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.SupplyUserMapper;
import com.bory.gad.purchase.service.ItemQueryService;
import com.bory.gad.purchase.vo.ItemVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** 物品档案读侧实现：查询强制带公司范围，动作列表由服务端计算。 */
@Service
public class ItemQueryServiceImpl implements ItemQueryService {

    private static final Logger log = LoggerFactory.getLogger(ItemQueryServiceImpl.class);

    private static final int OPTION_MAX_LIMIT = 200;

    private final ItemMapper itemMapper;

    private final SupplyUserMapper userMapper;

    public ItemQueryServiceImpl(ItemMapper itemMapper, SupplyUserMapper userMapper) {
        this.itemMapper = itemMapper;
        this.userMapper = userMapper;
    }

    @Override
    public IPage<ItemVO> page(ItemQuery query) {
        if (query.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), OPTION_MAX_LIMIT);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LambdaQueryWrapper<Item> wrapper = Wrappers.<Item>lambdaQuery()
                .eq(Item::getCompanyId, query.getCompanyId())
                .eq(query.getCategoryId() != null, Item::getCategoryId, query.getCategoryId())
                .eq(StringUtils.hasText(query.getItemType()), Item::getItemType, trim(query.getItemType()))
                .eq(StringUtils.hasText(query.getStatus()), Item::getStatus, trim(query.getStatus()))
                .eq(query.getInventoryControl() != null, Item::getInventoryControl, query.getInventoryControl());
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(Item::getItemName, keyword).or().like(Item::getItemCode, keyword));
        }
        wrapper.orderByDesc(Item::getUpdatedAt).orderByDesc(Item::getId);
        ActionContext context = ActionContext.load();
        IPage<Item> source = itemMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        IPage<ItemVO> result = source.convert(item -> toVO(item, context));
        fillOperatorNames(result.getRecords());
        return result;
    }

    @Override
    public ItemVO detail(Long companyId, Long id) {
        List<ItemVO> single = Collections.singletonList(toVO(requireItem(companyId, id), ActionContext.load()));
        fillOperatorNames(single);
        return single.get(0);
    }

    @Override
    public List<ItemVO> options(Long companyId, Long categoryId, String keyword, boolean includePending, int limit) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        int size = limit <= 0 ? 50 : Math.min(limit, OPTION_MAX_LIMIT);
        List<String> statuses = includePending
                ? Arrays.asList(ItemRules.STATUS_ACTIVE, ItemRules.STATUS_PENDING_CONFIRM)
                : Collections.singletonList(ItemRules.STATUS_ACTIVE);
        LambdaQueryWrapper<Item> wrapper = Wrappers.<Item>lambdaQuery()
                .eq(Item::getCompanyId, companyId)
                .in(Item::getStatus, statuses)
                .eq(categoryId != null, Item::getCategoryId, categoryId);
        String text = trim(keyword);
        if (StringUtils.hasText(text)) {
            wrapper.and(w -> w.like(Item::getItemName, text).or().like(Item::getItemCode, text));
        }
        wrapper.orderByAsc(Item::getItemCode).last("LIMIT " + size);
        ActionContext context = ActionContext.load();
        List<ItemVO> result = new ArrayList<>();
        for (Item item : itemMapper.selectList(wrapper)) {
            result.add(toVO(item, context));
        }
        return result;
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        return resolveActions(requireItem(companyId, id), ActionContext.load());
    }

    Item requireItem(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或物品ID");
        }
        Item item = itemMapper.selectOne(Wrappers.<Item>lambdaQuery()
                .eq(Item::getId, id)
                .eq(Item::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (item == null) {
            throw new ServiceException("物品档案不存在或无权访问");
        }
        return item;
    }

    private ItemVO toVO(Item item, ActionContext context) {
        ItemVO vo = new ItemVO();
        vo.setId(str(item.getId()));
        vo.setCompanyId(str(item.getCompanyId()));
        vo.setCategoryId(str(item.getCategoryId()));
        vo.setCategoryName(item.getCategoryNameSnapshot());
        vo.setItemCode(item.getItemCode());
        vo.setItemName(item.getItemName());
        vo.setAliasNames(item.getAliasNames());
        vo.setSpecification(item.getSpecification());
        vo.setBrand(item.getBrand());
        vo.setUnitCode(item.getUnitCode());
        vo.setPurchaseUnitCode(item.getPurchaseUnitCode());
        vo.setStockUnitCode(item.getStockUnitCode());
        vo.setPurchaseConversion(dec(item.getPurchaseConversion()));
        vo.setItemType(item.getItemType());
        vo.setInventoryControl(item.getInventoryControl());
        vo.setLotControl(item.getLotControl());
        vo.setQualityControl(item.getQualityControl());
        vo.setMinStockQty(dec(item.getMinStockQty()));
        vo.setMaxStockQty(dec(item.getMaxStockQty()));
        vo.setSafetyStockQty(dec(item.getSafetyStockQty()));
        vo.setDefaultPrice(dec(item.getDefaultPrice()));
        vo.setCurrencyCode(item.getCurrencyCode());
        vo.setDescription(item.getDescription());
        vo.setUsageScene(item.getUsageScene());
        vo.setStatus(item.getStatus());
        vo.setConfirmStatus(item.getConfirmStatus());
        vo.setSubmittedBy(str(item.getSubmittedBy()));
        vo.setSubmittedAt(time(item.getSubmittedAt()));
        vo.setConfirmedBy(str(item.getConfirmedBy()));
        vo.setConfirmedAt(time(item.getConfirmedAt()));
        vo.setConfirmRemark(item.getConfirmRemark());
        vo.setSuspendReason(item.getSuspendReason());
        vo.setCreatedFrom(item.getCreatedFrom());
        vo.setSourceBillId(str(item.getSourceBillId()));
        vo.setSupersededByItemId(str(item.getSupersededByItemId()));
        vo.setCreatedBy(str(item.getCreatedBy()));
        vo.setCreatedAt(time(item.getCreatedAt()));
        vo.setUpdatedBy(str(item.getUpdatedBy()));
        vo.setUpdatedAt(time(item.getUpdatedAt()));
        vo.setVersion(item.getVersionNo());
        vo.setAvailableActions(resolveActions(item, context));
        return vo;
    }

    /** 状态决定「能做什么」，权限与自审禁令决定「你能不能做」，两者都必须服务端算。 */
    private List<String> resolveActions(Item item, ActionContext context) {
        List<String> actions = new ArrayList<>();
        String status = item.getStatus();
        if (ItemRules.STATUS_DRAFT.equals(status)) {
            addIf(actions, context, SupplyActions.EDIT, SupplyPermissions.ITEM_EDIT);
            addIf(actions, context, SupplyActions.SUBMIT, SupplyPermissions.ITEM_SUBMIT);
            addIf(actions, context, SupplyActions.REMOVE, SupplyPermissions.ITEM_REMOVE);
        } else if (ItemRules.STATUS_PENDING_CONFIRM.equals(status)) {
            // 02.1.1 §10 没有「提交人撤回」这条边：待确认只能由他人确认或驳回
            // F6 自审禁止：新增人自己不出确认/驳回按钮，服务端命令层同样拦截
            if (!context.isSelf(item.getCreatedBy())) {
                addIf(actions, context, SupplyActions.CONFIRM, SupplyPermissions.ITEM_CONFIRM);
                addIf(actions, context, SupplyActions.REJECT, SupplyPermissions.ITEM_CONFIRM);
            }
        } else if (ItemRules.STATUS_ACTIVE.equals(status)) {
            addIf(actions, context, SupplyActions.EDIT, SupplyPermissions.ITEM_EDIT);
            addIf(actions, context, SupplyActions.SUSPEND, SupplyPermissions.ITEM_SUSPEND);
            addIf(actions, context, SupplyActions.CLOSE, SupplyPermissions.ITEM_CLOSE);
        } else if (ItemRules.STATUS_SUSPENDED.equals(status)) {
            addIf(actions, context, SupplyActions.RESUME, SupplyPermissions.ITEM_SUSPEND);
            addIf(actions, context, SupplyActions.CLOSE, SupplyPermissions.ITEM_CLOSE);
        }
        return actions;
    }

    private static void addIf(List<String> actions, ActionContext context, String action, String permission) {
        if (context.allows(permission)) {
            actions.add(action);
        }
    }

    /** 一次查询补齐当前页的操作人姓名，避免逐行取用户。 */
    private void fillOperatorNames(List<ItemVO> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (ItemVO row : rows) {
            addId(ids, row.getSubmittedBy());
            addId(ids, row.getConfirmedBy());
            addId(ids, row.getCreatedBy());
            addId(ids, row.getUpdatedBy());
        }
        if (ids.isEmpty()) {
            return;
        }
        Map<Long, String> names = new HashMap<>();
        for (Map<String, Object> row : userMapper.selectDisplayNames(ids)) {
            Object userId = row.get("userId");
            if (userId == null) {
                continue;
            }
            Object nick = row.get("nickName");
            Object login = row.get("userName");
            String display = nick == null ? (login == null ? null : login.toString()) : nick.toString();
            names.put(Long.valueOf(userId.toString()), display);
        }
        for (ItemVO row : rows) {
            row.setSubmittedByName(name(names, row.getSubmittedBy()));
            row.setConfirmedByName(name(names, row.getConfirmedBy()));
            row.setCreatedByName(name(names, row.getCreatedBy()));
            row.setUpdatedByName(name(names, row.getUpdatedBy()));
        }
    }

    private static String name(Map<Long, String> names, String id) {
        if (id == null) {
            return null;
        }
        try {
            return names.get(Long.valueOf(id));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static void addId(Set<Long> ids, String value) {
        if (value == null) {
            return;
        }
        try {
            ids.add(Long.valueOf(value));
        } catch (NumberFormatException ignored) {
            // 非数字 ID 不参与姓名解析
        }
    }

    /** 单次请求内的权限快照：权限判定不随行变化，逐行调用只是浪费。 */
    private static final class ActionContext {

        private final Set<String> granted = new HashSet<>();

        private final Long operatorId;

        private ActionContext(Set<String> granted, Long operatorId) {
            this.granted.addAll(granted);
            this.operatorId = operatorId;
        }

        static ActionContext load() {
            Set<String> codes = new HashSet<>();
            for (String permission : Arrays.asList(SupplyPermissions.ITEM_EDIT, SupplyPermissions.ITEM_SUBMIT,
                    SupplyPermissions.ITEM_CONFIRM, SupplyPermissions.ITEM_SUSPEND, SupplyPermissions.ITEM_CLOSE,
                    SupplyPermissions.ITEM_REMOVE)) {
                if (can(permission)) {
                    codes.add(permission);
                }
            }
            return new ActionContext(codes, currentUserId());
        }

        boolean allows(String permission) {
            return granted.contains(permission);
        }

        boolean isSelf(Long createdBy) {
            return createdBy != null && Objects.equals(operatorId, createdBy);
        }

        private static boolean can(String permission) {
            try {
                return SecurityUtils.hasPermi(permission);
            } catch (Exception ex) {
                log.warn("商品权限校验异常，按无权限处理: permission={}", permission, ex);
                return false;
            }
        }

        private static Long currentUserId() {
            try {
                return SecurityUtils.getUserId();
            } catch (Exception ex) {
                log.warn("ItemQueryServiceImpl 获取当前登录用户ID失败，按未登录处理", ex);
                return null;
            }
        }
    }

    private static String str(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String dec(java.math.BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static String time(java.time.LocalDateTime value) {
        return value == null ? null : value.toString().replace('T', ' ');
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
