package com.bory.gad.purchase.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.purchase.constants.ItemRules;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.ItemCategory;
import com.bory.gad.purchase.domain.ItemChangeLog;
import com.bory.gad.purchase.dto.ItemUpsertRequest;
import com.bory.gad.purchase.mapper.ItemCategoryMapper;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.SupplyDictMapper;
import com.bory.gad.purchase.service.ItemCommandService;
import com.bory.gad.purchase.support.ItemNormalizer;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 物品建档写侧编排（GAD-02.1.1 冻结口径）。
 *
 * <p>建档入口 A 落 DRAFT、入口 B 落 PENDING_CONFIRM；两条入口共用同一道确认闸门（D02）。
 * 编码只由统一编码引擎发号，前端传值一律拒绝（IT-E12）；company_id 与 created_by 取登录上下文（IT-E14）。
 */
@Service
public class ItemCommandServiceImpl implements ItemCommandService {

    private static final String BIZ = ItemTxService.BIZ;

    private static final String ENTRY_FORMAL = "FORMAL";

    private static final String ENTRY_QUICK = "PURCHASE_QUICK";

    private static final String UNIT_DICT = ItemRules.UNIT_DICT_CODE;

    private static final Set<String> ITEM_TYPES = new HashSet<>(Arrays.asList("CONSUMABLE", "DURABLE", "OTHER"));

    private final ItemMapper itemMapper;

    private final ItemCategoryMapper categoryMapper;

    private final SupplyDictMapper dictMapper;

    private final ItemTxService txService;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public ItemCommandServiceImpl(ItemMapper itemMapper, ItemCategoryMapper categoryMapper,
                                 SupplyDictMapper dictMapper, ItemTxService txService,
                                 IdempotencyGuard idempotencyGuard,
                                 CompanyScopeResolver companyScopeResolver,
                                 BusinessNumberGenerator numberGenerator) {
        this.itemMapper = itemMapper;
        this.categoryMapper = categoryMapper;
        this.dictMapper = dictMapper;
        this.txService = txService;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    @Override
    public String create(ItemUpsertRequest request, String idempotencyKey) {
        return doCreate(request, idempotencyKey, false);
    }

    /** 快速新增（§6）：判重命中返回已有物品，不新建。 */
    public String quickAdd(ItemUpsertRequest request, String idempotencyKey) {
        return doCreate(request, idempotencyKey, true);
    }

    private String doCreate(ItemUpsertRequest request, String rawKey, boolean quick) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (quick && request.getSourceBillId() == null) {
            throw new ServiceException("快速新增缺少来源请购单");
        }
        if (StringUtils.hasText(request.getItemCode())) {
            throw new ServiceException("物品编码由系统生成，不支持手工指定");
        }
        String nameNormalized = ItemNormalizer.name(request.getItemName());
        String specNormalized = ItemNormalizer.spec(request.getSpecification());
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CREATE", str(companyId),
                str(request.getCategoryId()), nameNormalized, specNormalized,
                trim(request.getUnitCode()), trim(request.getItemType()), str(request.getVersion())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        validate(request, quick);
        ItemCategory category = requireLeafCategory(companyId, request.getCategoryId());
        Item duplicate = findDuplicate(companyId, category.getId(), nameNormalized, specNormalized, null);
        if (duplicate != null) {
            if (quick) {
                return String.valueOf(duplicate.getId());
            }
            throw new ServiceException("已存在相同物品：" + duplicate.getItemCode() + " " + duplicate.getItemName()
                    + "，请直接选用而不是重复建档");
        }
        Item item = new Item();
        item.setCompanyId(companyId);
        item.setCategoryId(category.getId());
        item.setCategoryNameSnapshot(category.getCategoryName());
        item.setItemCode(numberGenerator.next(BIZ, null));
        applyEditableFields(item, request);
        item.setNameNormalized(nameNormalized);
        item.setSpecNormalized(specNormalized);
        item.setStatus(quick ? ItemRules.STATUS_PENDING_CONFIRM : ItemRules.STATUS_DRAFT);
        item.setConfirmStatus(ItemRules.CONFIRM_PENDING);
        item.setCreatedFrom(quick ? ENTRY_QUICK : ENTRY_FORMAL);
        item.setSourceBillId(quick ? request.getSourceBillId() : null);
        if (quick) {
            item.setSubmittedBy(operator.getOperatorId());
            item.setSubmittedAt(LocalDateTime.now());
        }
        try {
            return String.valueOf(txService.create(item, operator, key, fingerprint,
                    quick ? "QUICK_ADD" : "CREATE"));
        } catch (DuplicateKeyException ex) {
            Item winner = findDuplicate(companyId, category.getId(), nameNormalized, specNormalized, null);
            if (quick && winner != null) {
                return String.valueOf(winner.getId());
            }
            throw new ServiceException("并发创建冲突，请刷新后重试"
                    + (winner == null ? "" : "，已有物品：" + winner.getItemCode() + " " + winner.getItemName()));
        }
    }

    @Override
    public void update(ItemUpsertRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        Item current = require(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), "行政物品档案");
        if (ItemRules.STATUS_CLOSED.equals(current.getStatus())) {
            throw new ServiceException("已关闭的物品档案不可修改，需再用请另建（新编码）");
        }
        String nameNormalized = ItemNormalizer.name(request.getItemName());
        String specNormalized = ItemNormalizer.spec(request.getSpecification());
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "UPDATE", str(companyId), str(current.getId()),
                str(request.getVersion()), str(request.getCategoryId()), nameNormalized, specNormalized,
                trim(request.getUnitCode()), str(request.getInventoryControl())));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        validate(request, false);
        ItemCategory category = requireLeafCategory(companyId, request.getCategoryId());
        Item duplicate = findDuplicate(companyId, category.getId(), nameNormalized, specNormalized, current.getId());
        if (duplicate != null) {
            throw new ServiceException("已存在相同物品：" + duplicate.getItemCode() + " " + duplicate.getItemName());
        }
        List<ItemChangeLog> logs = new ArrayList<>();
        collectChange(logs, current, category, request, nameNormalized, operator);

        Item patch = new Item();
        patch.setId(current.getId());
        patch.setCompanyId(companyId);
        patch.setVersionNo(request.getVersion());
        patch.setCategoryId(category.getId());
        patch.setCategoryNameSnapshot(category.getCategoryName());
        patch.setNameNormalized(nameNormalized);
        patch.setSpecNormalized(specNormalized);
        applyEditableFields(patch, request);
        // 关键资料变更后确认结论作废：待确认重走确认，已生效保留原确认人
        if (!Objects.equals(current.getCategoryId(), category.getId())
                || !Objects.equals(current.getItemName(), request.getItemName())
                || !Objects.equals(current.getSpecification(), request.getSpecification())) {
            if (ItemRules.STATUS_PENDING_CONFIRM.equals(current.getStatus())) {
                patch.setConfirmStatus(ItemRules.CONFIRM_PENDING);
            }
        }
        if (!Objects.equals(current.getInventoryControl(), request.getInventoryControl())
                && request.getInventoryControl() != null) {
            patch.setStockManagedChangedAt(LocalDateTime.now());
        }
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.update(patch, logs, operator, key, fingerprint, request.getDescription());
    }

    @Override
    public void submit(Long companyId, Long id, Integer version, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        Item current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, "行政物品档案");
        ItemRules.assertStatusTransition(current.getStatus(), ItemRules.STATUS_PENDING_CONFIRM);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "SUBMIT", str(companyId), str(id), str(version)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (!StringUtils.hasText(current.getItemName()) || current.getCategoryId() == null
                || !StringUtils.hasText(current.getUnitCode())) {
            throw new ServiceException("必填资料不完整，无法提交确认");
        }
        ItemCategory category = requireLeafCategory(companyId, current.getCategoryId());
        Item duplicate = findDuplicate(companyId, category.getId(), current.getNameNormalized(),
                current.getSpecNormalized(), id);
        if (duplicate != null) {
            throw new ServiceException("已存在相同物品：" + duplicate.getItemCode() + " " + duplicate.getItemName());
        }
        Item patch = statusPatch(current, version, ItemRules.STATUS_PENDING_CONFIRM, operator);
        patch.setConfirmStatus(ItemRules.CONFIRM_PENDING);
        patch.setSubmittedBy(operator.getOperatorId());
        patch.setSubmittedAt(LocalDateTime.now());
        txService.transition(patch, current.getStatus(), SupplyActions.SUBMIT, null, null, null,
                operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, Integer version, String remark, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        Item current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, "行政物品档案");
        if (!ItemRules.STATUS_PENDING_CONFIRM.equals(current.getStatus())) {
            throw new ServiceException("仅待确认物品可执行确认，当前状态：" + current.getStatus());
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CONFIRM", str(companyId), str(id), str(version)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        // F6 自审禁止：created_by 由服务端取值，不接受前端传值（IT-E14）
        if (Objects.equals(current.getCreatedBy(), operator.getOperatorId())
                || Objects.equals(current.getSubmittedBy(), operator.getOperatorId())) {
            throw new ServiceException("不能确认本人新增的物品，请由其他确认人处理");
        }
        requireLeafCategory(companyId, current.getCategoryId());
        assertUnitActive(current.getUnitCode());
        // §10.4 确认时二次判重：不新建、不覆盖，改指存留物品并转 CLOSED
        Item winner = findDuplicate(companyId, current.getCategoryId(), current.getNameNormalized(),
                current.getSpecNormalized(), id);
        if (winner != null) {
            int repointed = itemMapper.repointDraftRequestLines(companyId, id, winner.getId(),
                    winner.getItemCode(), winner.getItemName(), winner.getSpecification(), winner.getUnitCode());
            txService.supersede(current, winner.getId(), operator,
                    "确认时命中同物，改指 " + winner.getItemCode() + " " + winner.getItemName()
                            + (repointed > 0 ? "；草稿请购明细已替换 " + repointed + " 行" : ""));
            return;
        }
        Item patch = statusPatch(current, version, ItemRules.STATUS_ACTIVE, operator);
        patch.setConfirmStatus(ItemRules.CONFIRM_CONFIRMED);
        patch.setConfirmedBy(operator.getOperatorId());
        patch.setConfirmedAt(LocalDateTime.now());
        patch.setConfirmRemark(trimToNull(remark, 500));
        patch.setItemCode(current.getItemCode());
        txService.transition(patch, current.getStatus(), SupplyActions.CONFIRM, SupplyActions.CONFIRM,
                "CONFIRM", trimToNull(remark, 500), operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyId, Long id, Integer version, String remark, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        Item current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, "行政物品档案");
        ItemRules.assertStatusTransition(current.getStatus(), ItemRules.STATUS_DRAFT);
        String reason = requireText(remark, "驳回原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REJECT", str(companyId), str(id),
                str(version), reason));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        // F7：驳回后单据行保留原值，只把物品退回草稿
        Item patch = statusPatch(current, version, ItemRules.STATUS_DRAFT, operator);
        patch.setConfirmStatus(ItemRules.CONFIRM_REJECTED);
        patch.setConfirmRemark(reason);
        patch.setItemCode(current.getItemCode());
        txService.transition(patch, current.getStatus(), SupplyActions.REJECT, SupplyActions.REJECT,
                "REJECT", reason, operator, key, fingerprint);
    }

    @Override
    public void suspend(Long companyId, Long id, Integer version, String reason, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        Item current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, "行政物品档案");
        ItemRules.assertStatusTransition(current.getStatus(), ItemRules.STATUS_SUSPENDED);
        String text = requireText(reason, "暂停原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "SUSPEND", str(companyId), str(id),
                str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Item patch = statusPatch(current, version, ItemRules.STATUS_SUSPENDED, operator);
        patch.setSuspendReason(text);
        patch.setItemCode(current.getItemCode());
        txService.transition(patch, current.getStatus(), SupplyActions.SUSPEND, null, null, text,
                operator, key, fingerprint);
    }

    @Override
    public void resume(Long companyId, Long id, Integer version, String reason, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        Item current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, "行政物品档案");
        ItemRules.assertStatusTransition(current.getStatus(), ItemRules.STATUS_ACTIVE);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "RESUME", str(companyId), str(id), str(version)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        // §10 恢复重校验分类与单位有效性
        requireLeafCategory(companyId, current.getCategoryId());
        assertUnitActive(current.getUnitCode());
        Item patch = statusPatch(current, version, ItemRules.STATUS_ACTIVE, operator);
        patch.setSuspendReason(null);
        patch.setItemCode(current.getItemCode());
        txService.transition(patch, current.getStatus(), SupplyActions.RESUME, null, null,
                trimToNull(reason, 500), operator, key, fingerprint);
    }

    @Override
    public void close(Long companyId, Long id, Integer version, String reason, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        Item current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, "行政物品档案");
        ItemRules.assertStatusTransition(current.getStatus(), ItemRules.STATUS_CLOSED);
        String text = requireText(reason, "关闭原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CLOSE", str(companyId), str(id),
                str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        BigDecimal onHand = itemMapper.sumOnHandQty(companyId, id);
        if (onHand != null && onHand.compareTo(BigDecimal.ZERO) > 0) {
            throw new ServiceException("该物品仍有库存余额 " + onHand.toPlainString() + "，只能暂停，请先盘清或调拨");
        }
        long openRefs = itemMapper.countOpenPurchaseRefs(companyId, id);
        if (openRefs > 0) {
            throw new ServiceException("存在未完结采购单据 " + openRefs + " 条，不能关闭，请先处理或暂停");
        }
        Item patch = statusPatch(current, version, ItemRules.STATUS_CLOSED, operator);
        patch.setSuspendReason(text);
        patch.setItemCode(current.getItemCode());
        txService.transition(patch, current.getStatus(), SupplyActions.CLOSE, null, null, text,
                operator, key, fingerprint);
    }

    @Override
    public void remove(Long companyId, Long id, Integer version, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        Item current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, "行政物品档案");
        if (!ItemRules.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿物品可删除；已提交或已生效的物品请改用关闭");
        }
        if (itemMapper.countOpenPurchaseRefs(companyId, id) > 0) {
            throw new ServiceException("该物品已被采购单据引用，不能删除");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REMOVE", str(companyId), str(id), str(version)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        // F3：编码作废保留，不回流流水池
        txService.remove(current, operator, key, fingerprint);
    }

    private Item statusPatch(Item current, Integer version, String toStatus, OperatorContext operator) {
        Item patch = new Item();
        patch.setId(current.getId());
        patch.setCompanyId(current.getCompanyId());
        patch.setVersionNo(version);
        patch.setStatus(toStatus);
        patch.setItemCode(current.getItemCode());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        return patch;
    }

    private void applyEditableFields(Item item, ItemUpsertRequest request) {
        item.setItemName(request.getItemName().trim());
        item.setAliasNames(trimToNull(request.getAliasNames(), 500));
        item.setSpecification(trimToNull(request.getSpecification(), 300));
        item.setBrand(trimToNull(request.getBrand(), 100));
        item.setUnitCode(request.getUnitCode().trim());
        item.setPurchaseUnitCode(trimToNull(request.getPurchaseUnitCode(), 32));
        item.setStockUnitCode(trimToNull(request.getStockUnitCode(), 32));
        item.setPurchaseConversion(request.getPurchaseConversion());
        item.setItemType(StringUtils.hasText(request.getItemType()) ? request.getItemType().trim() : "CONSUMABLE");
        item.setInventoryControl(request.getInventoryControl() == null ? 1 : request.getInventoryControl());
        item.setLotControl(request.getLotControl() == null ? 0 : request.getLotControl());
        item.setQualityControl(request.getQualityControl() == null ? 0 : request.getQualityControl());
        item.setMinStockQty(request.getMinStockQty());
        item.setMaxStockQty(request.getMaxStockQty());
        item.setSafetyStockQty(request.getSafetyStockQty());
        item.setDefaultPrice(request.getDefaultPrice());
        item.setCurrencyCode(trimToNull(request.getCurrencyCode(), 3));
        item.setDescription(trimToNull(request.getDescription(), 1000));
        item.setUsageScene(trimToNull(request.getUsageScene(), 500));
    }

    private void validate(ItemUpsertRequest request, boolean quick) {
        requireText(request.getItemName(), "物品名称", 200);
        if (request.getCategoryId() == null) {
            throw new ServiceException("请选择行政物品分类");
        }
        String unitCode = requireText(request.getUnitCode(), "计量单位", 32);
        assertUnitActive(unitCode);
        if (StringUtils.hasText(request.getItemType()) && !ITEM_TYPES.contains(request.getItemType().trim())) {
            throw new ServiceException("物品类别仅支持 CONSUMABLE/DURABLE/OTHER");
        }
        for (String candidate : new String[]{request.getPurchaseUnitCode(), request.getStockUnitCode()}) {
            if (StringUtils.hasText(candidate)) {
                assertUnitActive(candidate.trim());
            }
        }
        if (request.getPurchaseConversion() != null
                && request.getPurchaseConversion().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("采购单位换算系数必须大于 0");
        }
        String purchaseUnit = trimToNull(request.getPurchaseUnitCode(), 32);
        String stockUnit = trimToNull(request.getStockUnitCode(), 32);
        if (!quick && purchaseUnit != null && stockUnit != null && !purchaseUnit.equals(stockUnit)
                && request.getPurchaseConversion() == null) {
            throw new ServiceException("采购单位与库存单位不一致时必须填写换算系数");
        }
        requireNotNegative(request.getMinStockQty(), "最低库存");
        requireNotNegative(request.getMaxStockQty(), "最高库存");
        requireNotNegative(request.getSafetyStockQty(), "安全库存");
        requireNotNegative(request.getDefaultPrice(), "参考单价");
        if (request.getMinStockQty() != null && request.getMaxStockQty() != null
                && request.getMinStockQty().compareTo(request.getMaxStockQty()) > 0) {
            throw new ServiceException("最低库存不能大于最高库存");
        }
        assertFlag(request.getInventoryControl(), "是否库存管理");
        assertFlag(request.getLotControl(), "是否批次管理");
        assertFlag(request.getQualityControl(), "是否质量验收");
        if (!quick && Integer.valueOf(1).equals(request.getLotControl())
                && !Integer.valueOf(1).equals(request.getInventoryControl())) {
            throw new ServiceException("批次管理仅适用于纳入库存管理的物品");
        }
        String currency = trimToNull(request.getCurrencyCode(), 3);
        if (currency != null && currency.length() != 3) {
            throw new ServiceException("币种需为 3 位 ISO 代码");
        }
    }

    private void assertFlag(Integer value, String label) {
        if (value != null && value != 0 && value != 1) {
            throw new ServiceException(label + "仅支持 0/1");
        }
    }

    /** 叶子分类校验（§3.2 规则 2 / IT-E03）。 */
    private ItemCategory requireLeafCategory(Long companyId, Long categoryId) {
        ItemCategory category = categoryMapper.selectOne(com.baomidou.mybatisplus.core.toolkit.Wrappers
                .<ItemCategory>lambdaQuery()
                .eq(ItemCategory::getId, categoryId)
                .eq(ItemCategory::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (category == null) {
            throw new ServiceException("行政物品分类不存在或无权访问");
        }
        if (!"ACTIVE".equals(category.getStatus())) {
            throw new ServiceException("物品只能挂在启用末级分类");
        }
        if (categoryMapper.countChildren(companyId, categoryId) > 0) {
            throw new ServiceException("物品只能挂在末级分类，该分类下仍有子分类");
        }
        if (category.getCategoryLevel() != null && category.getCategoryLevel() > ItemRules.MAX_CATEGORY_LEVEL) {
            throw new ServiceException("分类层级最多五级");
        }
        return category;
    }

    /** 单位有效性（IT-E04）：停用或不存在都拒绝。 */
    private void assertUnitActive(String unitCode) {
        if (!StringUtils.hasText(unitCode)) {
            throw new ServiceException("请选择计量单位");
        }
        if (dictMapper.countActiveItem(UNIT_DICT, unitCode) <= 0) {
            throw new ServiceException("计量单位无效或已停用：" + unitCode);
        }
    }

    private Item findDuplicate(Long companyId, Long categoryId, String nameNormalized,
                               String specNormalized, Long excludeId) {
        List<Item> hits = itemMapper.selectDuplicates(companyId, categoryId,
                nameNormalized == null ? "" : nameNormalized,
                specNormalized == null ? "" : specNormalized,
                excludeId == null ? 0L : excludeId);
        return hits.isEmpty() ? null : hits.get(0);
    }

    /** F4：关键资料变更留痕；参考价、备注等非关键资料不留痕。 */
    private void collectChange(List<ItemChangeLog> logs, Item current, ItemCategory category,
                               ItemUpsertRequest request, String nameNormalized, OperatorContext operator) {
        logIfChanged(logs, current, "item_name", current.getItemName(),
                request.getItemName() == null ? null : request.getItemName().trim(), operator);
        logIfChanged(logs, current, "specification", current.getSpecification(),
                trimToNull(request.getSpecification(), 300), operator);
        logIfChanged(logs, current, "unit_code", current.getUnitCode(),
                request.getUnitCode() == null ? null : request.getUnitCode().trim(), operator);
        logIfChanged(logs, current, "category_id", str(current.getCategoryId()), str(category.getId()), operator);
        logIfChanged(logs, current, "brand", current.getBrand(), trimToNull(request.getBrand(), 100), operator);
        Integer targetInventory = request.getInventoryControl() == null ? current.getInventoryControl()
                : request.getInventoryControl();
        if (!Objects.equals(current.getInventoryControl(), targetInventory)) {
            boolean hadFlow = itemMapper.countStockFlow(current.getCompanyId(), current.getId()) > 0;
            if (Integer.valueOf(0).equals(targetInventory) && hadFlow) {
                throw new ServiceException("已有库存流水，不可改为非库存物品");
            }
            logIfChanged(logs, current, "inventory_control", str(current.getInventoryControl()),
                    str(targetInventory), operator);
        }
    }

    private void logIfChanged(List<ItemChangeLog> logs, Item current, String field,
                              String before, String after, OperatorContext operator) {
        if (Objects.equals(normalizeForCompare(before), normalizeForCompare(after))) {
            return;
        }
        logs.add(ItemChangeLog.of(current.getCompanyId(), current.getId(), current.getItemCode(), field,
                before, after, null, operator.getOperatorId(), operator.getOperatorName()));
    }

    private static String normalizeForCompare(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private Item require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或物品ID");
        }
        Item current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("物品档案不存在或无权访问");
        }
        return current;
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Integer value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String trimToNull(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new ServiceException("内容超长，最多 " + maxLength + " 字符");
        }
        return trimmed;
    }

    private static String requireText(String value, String label, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException(label + "不能为空");
        }
        return trimToNull(value, maxLength);
    }

    private static void requireNotNegative(BigDecimal value, String label) {
        if (value != null && value.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException(label + "不能为负数");
        }
    }
}
