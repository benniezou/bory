package com.bory.gad.dorm.residence.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormCheckoutApplication;
import com.bory.gad.dorm.residence.domain.DormCheckoutItem;
import com.bory.gad.dorm.residence.dto.DormCheckoutItemCheckRequest;
import com.bory.gad.dorm.residence.dto.DormCheckoutItemQuery;
import com.bory.gad.dorm.residence.dto.DormCheckoutItemReplaceRequest;
import com.bory.gad.dorm.residence.dto.DormCheckoutItemRequest;
import com.bory.gad.dorm.residence.mapper.DormCheckoutApplicationMapper;
import com.bory.gad.dorm.residence.mapper.DormCheckoutItemMapper;
import com.bory.gad.dorm.residence.service.IDormCheckoutItemService;
import com.bory.gad.dorm.residence.vo.DormCheckoutItemVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 退宿物品明细编排：表无 company_id，父退宿申请校验公司归属；列表必须指定退宿申请ID；
 * 仅草稿(DRAFT)状态的退宿申请可整体替换、核对、删除明细。
 */
@Service
public class DormCheckoutItemServiceImpl implements IDormCheckoutItemService {

    private final DormCheckoutItemTxService txService;

    private final DormCheckoutItemMapper itemMapper;

    private final DormCheckoutApplicationMapper checkoutMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormCheckoutItemServiceImpl(DormCheckoutItemTxService txService,
                                       DormCheckoutItemMapper itemMapper,
                                       DormCheckoutApplicationMapper checkoutMapper,
                                       IdempotencyGuard idempotencyGuard,
                                       CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.itemMapper = itemMapper;
        this.checkoutMapper = checkoutMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormCheckoutItemVO> page(DormCheckoutItemQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormResidenceSupport.requireCompany(query.getCompanyId());
        Long checkoutApplicationId = ValueFormats.requireId(query.getCheckoutApplicationId(), "退宿申请ID");
        requireCheckout(companyId, checkoutApplicationId);
        long pageNum = DormResidenceSupport.pageNum(query.getPageNum());
        long pageSize = DormResidenceSupport.pageSize(query.getPageSize());
        Page<DormCheckoutItem> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormCheckoutItem>lambdaQuery()
                .eq(DormCheckoutItem::getCheckoutApplicationId, checkoutApplicationId)
                .eq(StringUtils.hasText(query.getItemType()), DormCheckoutItem::getItemType,
                        DormResidenceSupport.normalizeOptionalOrNull(query.getItemType(),
                                DormResidenceConstants.CHECKOUT_ITEM_TYPES, "物品类型"))
                .eq(StringUtils.hasText(query.getItemCondition()), DormCheckoutItem::getItemCondition,
                        DormResidenceSupport.normalizeOptionalOrNull(query.getItemCondition(),
                                DormResidenceConstants.CHECKOUT_ITEM_CONDITIONS, "物品情况"))
                .orderByAsc(DormCheckoutItem::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(DormCheckoutItem::getItemName, query.getKeyword().trim());
        }
        IPage<DormCheckoutItem> source = itemMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormCheckoutItemVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormCheckoutItem> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormCheckoutItemVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormResidenceSupport.requireCompany(companyId);
        Long itemId = ValueFormats.requireId(id, "退宿物品明细ID");
        DormCheckoutItem item = itemMapper.selectById(itemId);
        if (item == null) {
            throw new ServiceException("退宿物品明细不存在或无权访问");
        }
        DormCheckoutApplication checkout = checkoutMapper.selectById(item.getCheckoutApplicationId());
        if (checkout == null || !resolvedCompanyId.equals(checkout.getCompanyId())) {
            throw new ServiceException("退宿物品明细不存在或无权访问");
        }
        return toVO(item);
    }

    @Override
    public int replace(DormCheckoutItemReplaceRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormResidenceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long checkoutApplicationId = ValueFormats.requireId(request.getCheckoutApplicationId(), "退宿申请ID");
        List<DormCheckoutItem> items = normalizeItems(request.getItems());
        String reason = DormResidenceConstants.DEFAULT_CHECKOUT_ITEM_REPLACE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        List<String> parts = new ArrayList<>();
        parts.add(DormResidenceConstants.BIZ_CHECKOUT_ITEM);
        parts.add(DormResidenceConstants.ACTION_REPLACE);
        parts.add(DormResidenceSupport.str(companyId));
        parts.add(DormResidenceSupport.str(checkoutApplicationId));
        parts.add(DormResidenceSupport.str(items.size()));
        for (DormCheckoutItem item : items) {
            parts.add(item.getItemType());
            parts.add(item.getItemName());
            parts.add(DormResidenceSupport.decimal(item.getExpectedQuantity()));
            parts.add(DormResidenceSupport.decimal(item.getActualQuantity()));
            parts.add(item.getItemCondition());
            parts.add(DormResidenceSupport.decimal(item.getDeductionAmount()));
            parts.add(item.getInspectionNote());
        }
        parts.add(reason);
        String fingerprint = RequestFingerprint.of(parts);
        Long replayed = idempotencyGuard.findReplayResult(DormResidenceConstants.BIZ_CHECKOUT_ITEM, key,
                fingerprint);
        if (replayed != null) {
            Long count = itemMapper.selectCount(Wrappers.<DormCheckoutItem>lambdaQuery()
                    .eq(DormCheckoutItem::getCheckoutApplicationId, checkoutApplicationId));
            return count == null ? 0 : count.intValue();
        }
        DormCheckoutApplication checkout = requireCheckout(companyId, checkoutApplicationId);
        if (!DormResidenceConstants.CHECKOUT_STATUS_DRAFT.equals(checkout.getStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的退宿申请可维护物品明细");
        }
        return txService.replace(checkout, items, reason, operator, key, fingerprint);
    }

    @Override
    public void delete(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormResidenceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long itemId = ValueFormats.requireId(id, "退宿物品明细ID");
        String reason = DormResidenceConstants.DEFAULT_CHECKOUT_ITEM_DELETE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(DormResidenceConstants.BIZ_CHECKOUT_ITEM,
                DormResidenceConstants.ACTION_DELETE, DormResidenceSupport.str(resolvedCompanyId),
                DormResidenceSupport.str(itemId), reason));
        Long replayed = idempotencyGuard.findReplayResult(DormResidenceConstants.BIZ_CHECKOUT_ITEM, key,
                fingerprint);
        if (replayed != null) {
            return;
        }
        DormCheckoutItem item = itemMapper.selectById(itemId);
        if (item == null) {
            throw new ServiceException("退宿物品明细不存在或无权访问");
        }
        DormCheckoutApplication checkout = requireCheckout(resolvedCompanyId, item.getCheckoutApplicationId());
        if (!DormResidenceConstants.CHECKOUT_STATUS_DRAFT.equals(checkout.getStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的退宿申请可删除物品明细");
        }
        txService.delete(checkout, item, reason, operator, key, fingerprint);
    }

    @Override
    public void check(Long companyId, Long id, DormCheckoutItemCheckRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormResidenceSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long itemId = ValueFormats.requireId(id, "退宿物品明细ID");
        String itemCondition = DormResidenceSupport.normalizeOptionalOrNull(request.getItemCondition(),
                DormResidenceConstants.CHECKOUT_ITEM_CONDITIONS, "物品情况");
        BigDecimal actualQuantity = DormResidenceSupport.optionalNotNegative(request.getActualQuantity(),
                "实际数量");
        BigDecimal deductionAmount = DormResidenceSupport.optionalNotNegative(request.getDeductionAmount(),
                "扣款金额");
        String inspectionNote = ValueFormats.trimToNull(request.getInspectionNote(),
                DormResidenceConstants.INSPECTION_NOTE_MAX_LEN, "检查备注");
        String reason = DormResidenceConstants.DEFAULT_CHECKOUT_ITEM_CHECK_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(DormResidenceConstants.BIZ_CHECKOUT_ITEM,
                DormResidenceConstants.ACTION_CHECK, DormResidenceSupport.str(resolvedCompanyId),
                DormResidenceSupport.str(itemId), itemCondition,
                DormResidenceSupport.decimal(actualQuantity), DormResidenceSupport.decimal(deductionAmount),
                inspectionNote, reason));
        Long replayed = idempotencyGuard.findReplayResult(DormResidenceConstants.BIZ_CHECKOUT_ITEM, key,
                fingerprint);
        if (replayed != null) {
            return;
        }
        DormCheckoutItem item = itemMapper.selectById(itemId);
        if (item == null) {
            throw new ServiceException("退宿物品明细不存在或无权访问");
        }
        DormCheckoutApplication checkout = requireCheckout(resolvedCompanyId, item.getCheckoutApplicationId());
        if (!DormResidenceConstants.CHECKOUT_STATUS_DRAFT.equals(checkout.getStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的退宿申请可核对物品明细");
        }
        DormCheckoutItem patch = DormResidenceSupport.copyCheckoutItem(item);
        if (itemCondition != null) {
            patch.setItemCondition(itemCondition);
        }
        if (request.getActualQuantity() != null) {
            patch.setActualQuantity(actualQuantity);
        }
        if (request.getDeductionAmount() != null) {
            patch.setDeductionAmount(deductionAmount);
        }
        if (StringUtils.hasText(request.getInspectionNote())) {
            patch.setInspectionNote(inspectionNote);
        }
        txService.check(checkout, item, patch, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormCheckoutApplication requireCheckout(Long companyId, Long checkoutApplicationId) {
        DormCheckoutApplication checkout = checkoutMapper.selectById(checkoutApplicationId);
        if (checkout == null || !companyId.equals(checkout.getCompanyId())) {
            throw new ServiceException("退宿申请不存在或无权访问");
        }
        return checkout;
    }

    private static List<DormCheckoutItem> normalizeItems(List<DormCheckoutItemRequest> requests) {
        List<DormCheckoutItem> items = new ArrayList<>();
        if (requests == null) {
            return items;
        }
        for (DormCheckoutItemRequest request : requests) {
            if (request == null) {
                throw new ServiceException("物品明细不能为空");
            }
            DormCheckoutItem item = new DormCheckoutItem();
            item.setItemType(DormResidenceSupport.normalizeRequired(request.getItemType(),
                    DormResidenceConstants.CHECKOUT_ITEM_TYPES, "物品类型"));
            item.setItemName(ValueFormats.requireText(request.getItemName(), "物品名称",
                    DormResidenceConstants.ITEM_NAME_MAX_LEN));
            item.setExpectedQuantity(DormResidenceSupport.optionalNotNegative(request.getExpectedQuantity(),
                    "应有数量"));
            item.setActualQuantity(DormResidenceSupport.optionalNotNegative(request.getActualQuantity(),
                    "实际数量"));
            item.setItemCondition(DormResidenceSupport.normalizeOptionalOrNull(request.getItemCondition(),
                    DormResidenceConstants.CHECKOUT_ITEM_CONDITIONS, "物品情况"));
            item.setDeductionAmount(DormResidenceSupport.optionalNotNegative(request.getDeductionAmount(),
                    "扣款金额"));
            item.setInspectionNote(ValueFormats.trimToNull(request.getInspectionNote(),
                    DormResidenceConstants.INSPECTION_NOTE_MAX_LEN, "检查备注"));
            items.add(item);
        }
        return items;
    }

    private DormCheckoutItemVO toVO(DormCheckoutItem item) {
        DormCheckoutItemVO vo = new DormCheckoutItemVO();
        vo.setId(ValueFormats.id(item.getId()));
        vo.setCheckoutApplicationId(ValueFormats.id(item.getCheckoutApplicationId()));
        vo.setItemType(item.getItemType());
        vo.setItemName(item.getItemName());
        vo.setExpectedQuantity(DormResidenceSupport.decimal(item.getExpectedQuantity()));
        vo.setActualQuantity(DormResidenceSupport.decimal(item.getActualQuantity()));
        vo.setItemCondition(item.getItemCondition());
        vo.setDeductionAmount(DormResidenceSupport.decimal(item.getDeductionAmount()));
        vo.setInspectionNote(item.getInspectionNote());
        vo.setCheckedBy(ValueFormats.id(item.getCheckedBy()));
        vo.setCheckedAt(ValueFormats.dateTime(item.getCheckedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(item.getCreatedAt()));
        return vo;
    }
}
