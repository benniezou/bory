package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.purchase.constants.ItemRules;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.ItemQuotation;
import com.bory.gad.purchase.domain.ItemSupplier;
import com.bory.gad.purchase.dto.ItemQuotationUpsertRequest;
import com.bory.gad.purchase.dto.ItemSupplierUpsertRequest;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.ItemQuotationMapper;
import com.bory.gad.purchase.mapper.ItemSupplierMapper;
import com.bory.gad.purchase.service.ItemSupplierService;
import com.bory.gad.purchase.vo.ItemQuotationVO;
import com.bory.gad.purchase.vo.ItemSupplierVO;
import com.bory.gad.vendor.gateway.SupplierGateway;
import com.bory.gad.vendor.gateway.SupplierSnapshot;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 物品供应商关联 + 报价历史（GAD-02.1.2）。
 *
 * <p>关联状态机（§7）：PENDING→ACTIVE（确认，SV-E09 确认人≠建档人）⇄ SUSPENDED，
 * 任意非终止态 → TERMINATED（终态，SV-E08）。本表无 version_no：
 * 流转全部走带 status 前置谓词的原子 SQL，0 行即状态冲突。
 *
 * <p>供应商主数据经 {@code SupplierGateway} 取数，当前无实现 → 建档/报价 fail-closed；
 * 读取历史数据不因网关缺失而失败（供应商名留空）。
 */
@Service
public class ItemSupplierServiceImpl implements ItemSupplierService {

    private static final String BIZ = "GAD_ITEM_SUPPLIER";

    private static final String BIZ_QUOTATION = "GAD_ITEM_QUOTATION";

    static final String ST_PENDING = "PENDING";

    static final String ST_ACTIVE = "ACTIVE";

    static final String ST_SUSPENDED = "SUSPENDED";

    static final String ST_TERMINATED = "TERMINATED";

    private static final String LABEL = "物品供应商关联";

    private static final Set<String> PRICE_TYPES = new HashSet<>(Arrays.asList("CONTRACT", "QUOTE", "HISTORY"));

    private static final Set<String> QUOTATION_SOURCE_TYPES =
            new HashSet<>(Arrays.asList("MANUAL", "HISTORY", "IMPORT", "QUOTE_DOC"));

    private final ItemSupplierMapper linkageMapper;

    private final ItemQuotationMapper quotationMapper;

    private final ItemMapper itemMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final ObjectProvider<SupplierGateway> supplierGatewayProvider;

    private final BusinessNumberGenerator numberGenerator;

    public ItemSupplierServiceImpl(ItemSupplierMapper linkageMapper, ItemQuotationMapper quotationMapper,
                                   ItemMapper itemMapper, AuditTrail auditTrail,
                                   IdempotencyGuard idempotencyGuard,
                                   CompanyScopeResolver companyScopeResolver,
                                   ObjectProvider<SupplierGateway> supplierGatewayProvider,
                                   BusinessNumberGenerator numberGenerator) {
        this.linkageMapper = linkageMapper;
        this.quotationMapper = quotationMapper;
        this.itemMapper = itemMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.supplierGatewayProvider = supplierGatewayProvider;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 关联查询

    @Override
    public IPage<ItemSupplierVO> pageLinkages(Long companyId, Long itemId, String status, String keyword,
                                              long pageNum, long pageSize) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        long size = pageSize <= 0L ? 10L : Math.min(pageSize, 200L);
        long page = pageNum <= 0L ? 1L : pageNum;
        LambdaQueryWrapper<ItemSupplier> wrapper = Wrappers.<ItemSupplier>lambdaQuery()
                .eq(ItemSupplier::getCompanyId, companyId)
                .eq(itemId != null, ItemSupplier::getItemId, itemId)
                .eq(StringUtils.hasText(status), ItemSupplier::getStatus, trim(status));
        String text = trim(keyword);
        if (StringUtils.hasText(text)) {
            wrapper.and(w -> w.like(ItemSupplier::getSupplierItemCode, text)
                    .or().like(ItemSupplier::getSupplierItemName, text));
        }
        wrapper.orderByDesc(ItemSupplier::getUpdatedAt).orderByDesc(ItemSupplier::getId);
        IPage<ItemSupplier> source = linkageMapper.selectPage(new Page<>(page, size), wrapper);
        Map<Long, Item> items = loadItems(source.getRecords());
        return source.convert(row -> toVO(row, items.get(row.getItemId())));
    }

    @Override
    public List<ItemSupplierVO> options(Long companyId, Long itemId) {
        if (companyId == null || itemId == null) {
            throw new ServiceException("缺少公司ID或物品ID");
        }
        List<ItemSupplier> rows = linkageMapper.selectActiveByItem(companyId, itemId);
        Map<Long, Item> items = loadItems(rows);
        List<ItemSupplierVO> result = new ArrayList<>();
        for (ItemSupplier row : rows) {
            result.add(toVO(row, items.get(row.getItemId())));
        }
        return result;
    }

    @Override
    public ItemSupplierVO detail(Long companyId, Long id) {
        ItemSupplier current = requireLinkage(companyId, id);
        Item item = current.getItemId() == null ? null : itemMapper.selectById(current.getItemId());
        return toVO(current, item);
    }

    // ------------------------------------------------------------ 关联写侧

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(ItemSupplierUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getItemId() == null || request.getSupplierId() == null) {
            throw new ServiceException("请选择物品与供应商");
        }
        BigDecimal factor = requireFactor(request.getItemQtyPerSupplierUnit());
        assertFlags(request.getIsDefault(), request.getIsPreferred());
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CREATE", str(companyId),
                str(request.getItemId()), str(request.getSupplierId()), factor.toPlainString(),
                trim(request.getPriceType()), str(request.getIsDefault()), str(request.getIsPreferred()),
                trim(request.getSupplierItemCode()), trim(request.getRemark())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        // SV-E02：物品须生效才能建立供货关联
        Item item = requireActiveItem(companyId, request.getItemId());
        // SV-E03：供应商主数据有效性（网关未接入时 fail-closed）
        SupplierSnapshot supplier = requireSupplier(companyId, request.getSupplierId());
        // SV-E01：同物品+供应商唯一
        if (linkageMapper.countSamePair(companyId, request.getItemId(), request.getSupplierId()) > 0) {
            throw new ServiceException("该物品与该供应商已存在关联，请直接编辑现有记录");
        }
        validateLinkageDates(request);
        ItemSupplier row = new ItemSupplier();
        row.setCompanyId(companyId);
        row.setItemId(item.getId());
        row.setSupplierId(supplier.getSupplierId());
        row.setSupplierItemCode(trimToNull(request.getSupplierItemCode(), 100, "供应商物料号"));
        row.setSupplierItemName(trimToNull(request.getSupplierItemName(), 200, "供应商物料名称"));
        row.setQuotedPrice(requireNotNegative(request.getQuotedPrice(), "参考报价"));
        row.setItemQtyPerSupplierUnit(factor);
        row.setSupplierUnitCode(trimToNull(request.getSupplierUnitCode(), 32, "供应商单位"));
        row.setContractPrice(requireNotNegative(request.getContractPrice(), "协议价"));
        row.setTaxRate(requireNotNegative(request.getTaxRate(), "税率"));
        row.setPriceType(StringUtils.hasText(request.getPriceType())
                ? assertPriceType(request.getPriceType()) : "QUOTE");
        row.setIsDefault(request.getIsDefault() == null ? 0 : request.getIsDefault());
        row.setIsPreferred(request.getIsPreferred() == null ? 0 : request.getIsPreferred());
        row.setCurrencyCode(StringUtils.hasText(request.getCurrencyCode())
                ? request.getCurrencyCode().trim().toUpperCase() : "CNY");
        row.setLeadTimeDays(request.getLeadTimeDays());
        row.setStatus(ST_PENDING);
        row.setEffectiveFrom(parseDate(request.getEffectiveFrom(), "生效开始日期"));
        row.setEffectiveTo(parseDate(request.getEffectiveTo(), "生效结束日期"));
        row.setRemark(trimToNull(request.getRemark(), 500, "备注"));
        row.setCreatedBy(operator.getOperatorId());
        row.setCreatedAt(LocalDateTime.now());
        row.setUpdatedBy(operator.getOperatorId());
        row.setUpdatedAt(LocalDateTime.now());
        try {
            linkageMapper.insert(row);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("并发创建冲突：该物品与该供应商已存在关联");
        }
        auditTrail.logStatus(companyId, BIZ, row.getId(), StatusLog.DIM_BUSINESS,
                null, ST_PENDING, "CREATE", operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, row.getId(), companyId, operator.getOperatorId());
        return String.valueOf(row.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(ItemSupplierUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        ItemSupplier current = requireLinkage(companyId, request.getId());
        if (ST_TERMINATED.equals(current.getStatus())) {
            throw new ServiceException("已终止的合作为终态，不能再修改（SV-E08）");
        }
        // D01 身份字段：物品/供应商不可变更，传了不一致即报错，不静默忽略
        if (request.getItemId() != null && !Objects.equals(request.getItemId(), current.getItemId())) {
            throw new ServiceException("关联建立后不能更换物品，请删除重建（终止后不可重开，见交付报告）");
        }
        if (request.getSupplierId() != null && !Objects.equals(request.getSupplierId(), current.getSupplierId())) {
            throw new ServiceException("关联建立后不能更换供应商，请删除重建");
        }
        BigDecimal factor = requireFactor(request.getItemQtyPerSupplierUnit() == null
                ? current.getItemQtyPerSupplierUnit() : request.getItemQtyPerSupplierUnit());
        assertFlags(request.getIsDefault(), request.getIsPreferred());
        validateLinkageDates(request);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "UPDATE", str(companyId), str(current.getId()),
                factor.toPlainString(), trim(request.getSupplierItemCode()), trim(request.getSupplierItemName()),
                decStr(request.getQuotedPrice()), decStr(request.getContractPrice()), trim(request.getPriceType()),
                str(request.getIsDefault()), str(request.getIsPreferred()), str(request.getLeadTimeDays()),
                trim(request.getEffectiveFrom()), trim(request.getEffectiveTo()), trim(request.getRemark())));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ItemSupplier patch = new ItemSupplier();
        patch.setId(current.getId());
        patch.setSupplierItemCode(trimToNull(request.getSupplierItemCode(), 100, "供应商物料号"));
        patch.setSupplierItemName(trimToNull(request.getSupplierItemName(), 200, "供应商物料名称"));
        patch.setQuotedPrice(requireNotNegative(request.getQuotedPrice(), "参考报价"));
        patch.setItemQtyPerSupplierUnit(factor);
        patch.setSupplierUnitCode(trimToNull(request.getSupplierUnitCode(), 32, "供应商单位"));
        patch.setContractPrice(requireNotNegative(request.getContractPrice(), "协议价"));
        patch.setTaxRate(requireNotNegative(request.getTaxRate(), "税率"));
        if (StringUtils.hasText(request.getPriceType())) {
            patch.setPriceType(assertPriceType(request.getPriceType()));
        }
        patch.setIsDefault(request.getIsDefault());
        patch.setIsPreferred(request.getIsPreferred());
        if (StringUtils.hasText(request.getCurrencyCode())) {
            patch.setCurrencyCode(request.getCurrencyCode().trim().toUpperCase());
        }
        patch.setLeadTimeDays(request.getLeadTimeDays());
        patch.setEffectiveFrom(parseDate(request.getEffectiveFrom(), "生效开始日期"));
        patch.setEffectiveTo(parseDate(request.getEffectiveTo(), "生效结束日期"));
        patch.setRemark(trimToNull(request.getRemark(), 500, "备注"));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        linkageMapper.updateById(patch);
        if (ST_ACTIVE.equals(current.getStatus())) {
            demoteCompetitors(current, patch.getIsDefault(), patch.getIsPreferred());
        }
        idempotencyGuard.record(BIZ, key, fingerprint, current.getId(), companyId, operator.getOperatorId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        ItemSupplier current = requireLinkage(companyId, id);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CONFIRM", str(companyId), str(id)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (!ST_PENDING.equals(current.getStatus())) {
            throw new ServiceException("仅待确认的关联可执行确认，当前状态：" + current.getStatus());
        }
        // SV-E09：确认人不得是建档人
        if (Objects.equals(current.getCreatedBy(), operator.getOperatorId())) {
            throw new ServiceException("不能确认本人建立的关联，请由他人复核");
        }
        requireActiveItem(companyId, current.getItemId());
        transitionStatus(companyId, current, ST_PENDING, ST_ACTIVE, "CONFIRM", operator, key, fingerprint, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void suspend(Long companyId, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        ItemSupplier current = requireLinkage(companyId, id);
        String text = requireText(reason, "暂停原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "SUSPEND", str(companyId), str(id), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        // 本表没有暂停原因列：原因只落 gad_status_log.reason（缺列说明见交付报告）
        transitionStatus(companyId, current, ST_ACTIVE, ST_SUSPENDED, "SUSPEND", operator, key, fingerprint, text);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resume(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        ItemSupplier current = requireLinkage(companyId, id);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "RESUME", str(companyId), str(id)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        requireActiveItem(companyId, current.getItemId());
        transitionStatus(companyId, current, ST_SUSPENDED, ST_ACTIVE, "RESUME", operator, key, fingerprint, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void terminate(Long companyId, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        ItemSupplier current = requireLinkage(companyId, id);
        String text = requireText(reason, "终止原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "TERMINATE", str(companyId), str(id), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (ST_TERMINATED.equals(current.getStatus())) {
            throw new ServiceException("该关联已是终止状态");
        }
        int rows = linkageMapper.terminate(companyId, id, text, operator.getOperatorId());
        if (rows == 0) {
            throw new ServiceException("终止未生效（状态已变更），请刷新后重试");
        }
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                current.getStatus(), ST_TERMINATED, "TERMINATE", operator, text);
        auditTrail.logReview(companyId, BIZ, id, "ITEM-" + current.getItemId(), "TERMINATE",
                current.getStatus(), ST_TERMINATED, operator, text, null);
        idempotencyGuard.record(BIZ, key, fingerprint, id, companyId, operator.getOperatorId());
    }

    // ------------------------------------------------------------ 报价历史

    @Override
    public List<ItemQuotationVO> listQuotations(Long companyId, Long itemId, Long supplierId, int limit) {
        if (companyId == null || itemId == null) {
            throw new ServiceException("缺少公司ID或物品ID");
        }
        int size = limit <= 0 ? 50 : Math.min(limit, 200);
        List<ItemQuotationVO> result = new ArrayList<>();
        for (ItemQuotation row : quotationMapper.selectHistory(companyId, itemId, supplierId, size)) {
            result.add(toQuotationVO(row));
        }
        return result;
    }

    @Override
    public ItemQuotationVO currentQuotation(Long companyId, Long itemId, Long supplierId) {
        if (companyId == null || itemId == null) {
            throw new ServiceException("缺少公司ID或物品ID");
        }
        ItemQuotation row = quotationMapper.selectCurrentEffective(companyId, itemId, supplierId);
        return row == null ? null : toQuotationVO(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String createQuotation(ItemQuotationUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String manualNo = trimToNull(request.getQuotationNo(), 64, "报价编号");
        if (request.getItemId() == null || request.getSupplierId() == null) {
            throw new ServiceException("请选择物品与供应商");
        }
        BigDecimal price = requirePositive(request.getQuotedPrice(), "报价单价");
        LocalDate validFrom = parseDate(request.getValidFrom(), "报价生效日期");
        LocalDate validTo = parseDate(request.getValidTo(), "报价有效期至");
        if (validTo == null) {
            throw new ServiceException("报价必须填写有效期（Q3：过期报价不参与比价）");
        }
        if (validFrom != null && validTo.isBefore(validFrom)) {
            throw new ServiceException("报价有效期截止日不能早于生效日");
        }
        String sourceType = StringUtils.hasText(request.getSourceType())
                ? request.getSourceType().trim().toUpperCase() : "MANUAL";
        if (!QUOTATION_SOURCE_TYPES.contains(sourceType)) {
            throw new ServiceException("报价来源仅支持 MANUAL/HISTORY/IMPORT/QUOTE_DOC");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_QUOTATION, "CREATE", str(companyId),
                nvl(manualNo), str(request.getItemId()), str(request.getSupplierId()), price.toPlainString(),
                trim(request.getCurrencyCode()), trim(request.getUnitCode()),
                decStr(request.getMinOrderQty()), decStr(request.getTaxRate()),
                str(request.getLeadTimeDays()), nvl(request.getValidFrom()), nvl(request.getValidTo()),
                sourceType, trim(request.getRemark())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ_QUOTATION, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        if (manualNo != null && quotationMapper.countSameNo(companyId, manualNo) > 0) {
            throw new ServiceException("报价编号已存在：" + manualNo);
        }
        String quotationNo = manualNo != null ? manualNo : numberGenerator.next(BIZ_QUOTATION, null);
        Item item = requireItemExists(companyId, request.getItemId());
        SupplierSnapshot supplier = requireSupplier(companyId, request.getSupplierId());
        requireNotNegative(request.getMinOrderQty(), "最小起订量");
        requireNotNegative(request.getTaxRate(), "税率");
        ItemQuotation row = new ItemQuotation();
        row.setCompanyId(companyId);
        row.setQuotationNo(quotationNo);
        row.setItemId(item.getId());
        row.setItemCodeSnapshot(item.getItemCode());
        row.setSupplierId(supplier.getSupplierId());
        row.setSupplierNameSnapshot(supplier.getSupplierName());
        row.setUnitCode(trimToNull(request.getUnitCode(), 32, "计价单位"));
        row.setQuotedPrice(price);
        row.setCurrencyCode(StringUtils.hasText(request.getCurrencyCode())
                ? request.getCurrencyCode().trim().toUpperCase() : "CNY");
        row.setMinOrderQty(request.getMinOrderQty());
        row.setTaxRate(request.getTaxRate());
        row.setLeadTimeDays(request.getLeadTimeDays());
        row.setValidFrom(validFrom == null ? LocalDate.now() : validFrom);
        row.setValidTo(validTo);
        row.setSourceType(sourceType);
        row.setIsConfirmed(0);
        row.setIsVoid(0);
        row.setIsCorrected(0);
        row.setAttachmentRefs(normalizeAttachmentRefs(request.getAttachmentRefs()));
        row.setRemark(trimToNull(request.getRemark(), 500, "备注"));
        row.setVersionNo(0);
        row.setDelFlag("0");
        row.setCreatedBy(operator.getOperatorId());
        row.setCreatedAt(LocalDateTime.now());
        row.setUpdatedBy(operator.getOperatorId());
        row.setUpdatedAt(LocalDateTime.now());
        try {
            quotationMapper.insert(row);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("并发创建冲突：报价编号已存在 " + quotationNo);
        }
        idempotencyGuard.record(BIZ_QUOTATION, key, fingerprint, row.getId(), companyId, operator.getOperatorId());
        return String.valueOf(row.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void voidQuotation(Long companyId, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        ItemQuotation current = requireQuotation(companyId, id);
        String text = requireText(reason, "作废原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_QUOTATION, "VOID", str(companyId),
                str(id), text));
        if (idempotencyGuard.findReplayResult(BIZ_QUOTATION, key, fingerprint) != null) {
            return;
        }
        if (Integer.valueOf(1).equals(current.getIsVoid())) {
            throw new ServiceException("该报价已作废，无需重复操作");
        }
        if (Integer.valueOf(1).equals(current.getIsCorrected())) {
            throw new ServiceException("该报价已被更正，请作废更正后的现行记录（Q6：更正链仅一层）");
        }
        // Q5：作废 = is_void 状态位 + 原因必填，记录保留在历史中（不再逻辑删除）
        int rows = quotationMapper.markVoid(id, companyId, text, operator.getOperatorId());
        OptimisticLockUtils.checkUpdated(rows, "报价记录");
        auditTrail.logStatus(companyId, BIZ_QUOTATION, id, StatusLog.DIM_BUSINESS,
                "ACTIVE", "VOID", "VOID", operator, text);
        idempotencyGuard.record(BIZ_QUOTATION, key, fingerprint, id, companyId, operator.getOperatorId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmQuotation(Long companyId, Long id, String comment, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        ItemQuotation current = requireQuotation(companyId, id);
        String note = trimToNull(comment, 500, "确认意见");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_QUOTATION, "CONFIRM", str(companyId),
                str(id), nvl(note)));
        if (idempotencyGuard.findReplayResult(BIZ_QUOTATION, key, fingerprint) != null) {
            return;
        }
        if (Integer.valueOf(1).equals(current.getIsVoid())) {
            throw new ServiceException("已作废的报价不能确认");
        }
        if (Integer.valueOf(1).equals(current.getIsCorrected())) {
            throw new ServiceException("已被更正的报价不能确认，请确认更正后的记录");
        }
        if (Integer.valueOf(1).equals(current.getIsConfirmed())) {
            throw new ServiceException("该报价已确认，无需重复操作");
        }
        // Q4：确认写 gad_review_record（business_type=SUPPLY_QUOTATION），不新建评审表
        int rows = quotationMapper.markConfirmed(id, companyId, operator.getOperatorId());
        OptimisticLockUtils.checkUpdated(rows, "报价记录");
        auditTrail.logStatus(companyId, BIZ_QUOTATION, id, StatusLog.DIM_BUSINESS,
                "UNCONFIRMED", "CONFIRMED", "CONFIRM", operator, note);
        auditTrail.logReview(companyId, "SUPPLY_QUOTATION", id, current.getQuotationNo(), "CONFIRM",
                "UNCONFIRMED", "CONFIRMED", operator, note, null);
        idempotencyGuard.record(BIZ_QUOTATION, key, fingerprint, id, companyId, operator.getOperatorId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String correctQuotation(Long companyId, Long id, ItemQuotationUpsertRequest request,
                                   String correctReason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        ItemQuotation original = requireQuotation(companyId, id);
        String reason = requireText(correctReason, "更正原因", 500);
        if (Integer.valueOf(1).equals(original.getIsVoid())) {
            throw new ServiceException("已作废的报价不能再更正（Q5：作废与更正互斥）");
        }
        if (Integer.valueOf(1).equals(original.getIsCorrected())) {
            throw new ServiceException("该报价已被更正过，更正链仅保留一层，请基于更正后的记录继续操作（Q6）");
        }
        BigDecimal price = requirePositive(request.getQuotedPrice(), "报价单价");
        LocalDate validFrom = parseDate(request.getValidFrom(), "报价生效日期");
        LocalDate validTo = parseDate(request.getValidTo(), "报价有效期至");
        if (validTo == null) {
            throw new ServiceException("报价必须填写有效期（Q3：过期报价不参与比价）");
        }
        if (validFrom != null && validTo.isBefore(validFrom)) {
            throw new ServiceException("报价有效期截止日不能早于生效日");
        }
        requireNotNegative(request.getMinOrderQty(), "最小起订量");
        requireNotNegative(request.getTaxRate(), "税率");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_QUOTATION, "CORRECT", str(companyId),
                str(id), reason, price.toPlainString(), nvl(request.getValidFrom()), nvl(request.getValidTo()),
                trim(request.getCurrencyCode()), trim(request.getUnitCode()),
                decStr(request.getMinOrderQty()), decStr(request.getTaxRate()),
                str(request.getLeadTimeDays()), trim(request.getRemark())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ_QUOTATION, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        // Q5/Q6：更正 = 新增记录（corrected_from_id 指向原记录）+ 原记录 is_corrected=1，链仅一层
        int marked = quotationMapper.markCorrected(id, companyId, reason, operator.getOperatorId());
        OptimisticLockUtils.checkUpdated(marked, "原报价记录");
        String quotationNo = numberGenerator.next(BIZ_QUOTATION, null);
        LocalDateTime now = LocalDateTime.now();
        ItemQuotation row = new ItemQuotation();
        row.setCompanyId(companyId);
        row.setQuotationNo(quotationNo);
        row.setItemId(original.getItemId());
        row.setItemCodeSnapshot(original.getItemCodeSnapshot());
        row.setSupplierId(original.getSupplierId());
        row.setSupplierNameSnapshot(original.getSupplierNameSnapshot());
        row.setUnitCode(StringUtils.hasText(request.getUnitCode())
                ? trimToNull(request.getUnitCode(), 32, "计价单位") : original.getUnitCode());
        row.setQuotedPrice(price);
        row.setCurrencyCode(StringUtils.hasText(request.getCurrencyCode())
                ? request.getCurrencyCode().trim().toUpperCase() : original.getCurrencyCode());
        row.setMinOrderQty(request.getMinOrderQty() == null ? original.getMinOrderQty() : request.getMinOrderQty());
        row.setTaxRate(request.getTaxRate() == null ? original.getTaxRate() : request.getTaxRate());
        row.setLeadTimeDays(request.getLeadTimeDays() == null
                ? original.getLeadTimeDays() : request.getLeadTimeDays());
        row.setValidFrom(validFrom == null ? LocalDate.now() : validFrom);
        row.setValidTo(validTo);
        row.setSourceType(original.getSourceType());
        row.setIsConfirmed(0);
        row.setIsVoid(0);
        row.setIsCorrected(0);
        row.setAttachmentRefs(normalizeAttachmentRefs(StringUtils.hasText(request.getAttachmentRefs())
                ? request.getAttachmentRefs() : original.getAttachmentRefs()));
        row.setRemark(trimToNull(request.getRemark(), 500, "备注"));
        row.setCorrectedFromId(original.getId());
        row.setCorrectReason(reason);
        row.setVersionNo(0);
        row.setDelFlag("0");
        row.setCreatedBy(operator.getOperatorId());
        row.setCreatedAt(now);
        row.setUpdatedBy(operator.getOperatorId());
        row.setUpdatedAt(now);
        try {
            quotationMapper.insert(row);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("并发更正冲突：报价编号已存在 " + quotationNo);
        }
        auditTrail.logStatus(companyId, BIZ_QUOTATION, id, StatusLog.DIM_BUSINESS,
                "ACTIVE", "CORRECTED", "CORRECT", operator, reason);
        idempotencyGuard.record(BIZ_QUOTATION, key, fingerprint, row.getId(), companyId, operator.getOperatorId());
        return String.valueOf(row.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String convertQuotation(Long companyId, Long quotationId, BigDecimal itemQtyPerSupplierUnit,
                                   String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        ItemQuotation quotation = requireQuotation(companyId, quotationId);
        BigDecimal factor = itemQtyPerSupplierUnit == null ? BigDecimal.ONE : itemQtyPerSupplierUnit;
        if (factor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("换算系数必须大于 0（SV-E04）");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CONVERT", str(companyId), str(quotationId),
                factor.toPlainString()));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ItemSupplier existing = linkageMapper.selectOne(Wrappers.<ItemSupplier>lambdaQuery()
                .eq(ItemSupplier::getCompanyId, companyId)
                .eq(ItemSupplier::getItemId, quotation.getItemId())
                .eq(ItemSupplier::getSupplierId, quotation.getSupplierId())
                .last("LIMIT 1"));
        LocalDateTime now = LocalDateTime.now();
        if (existing == null) {
            requireActiveItem(companyId, quotation.getItemId());
            ItemSupplier row = new ItemSupplier();
            row.setCompanyId(companyId);
            row.setItemId(quotation.getItemId());
            row.setSupplierId(quotation.getSupplierId());
            row.setQuotedPrice(quotation.getQuotedPrice());
            row.setItemQtyPerSupplierUnit(factor);
            row.setSupplierUnitCode(quotation.getUnitCode());
            row.setTaxRate(quotation.getTaxRate());
            row.setPriceType("QUOTE");
            row.setSourceQuotationId(quotation.getId());
            row.setCurrencyCode(StringUtils.hasText(quotation.getCurrencyCode())
                    ? quotation.getCurrencyCode() : "CNY");
            row.setLeadTimeDays(quotation.getLeadTimeDays());
            row.setIsDefault(0);
            row.setIsPreferred(0);
            row.setStatus(ST_PENDING);
            row.setEffectiveFrom(quotation.getValidFrom());
            row.setEffectiveTo(quotation.getValidTo());
            row.setRemark("由报价 " + quotation.getQuotationNo() + " 转入");
            row.setCreatedBy(operator.getOperatorId());
            row.setCreatedAt(now);
            row.setUpdatedBy(operator.getOperatorId());
            row.setUpdatedAt(now);
            try {
                linkageMapper.insert(row);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("并发创建冲突：该物品与该供应商已存在关联");
            }
            auditTrail.logStatus(companyId, BIZ, row.getId(), StatusLog.DIM_BUSINESS,
                    null, ST_PENDING, "CONVERT", operator, "报价转关联 " + quotation.getQuotationNo());
            idempotencyGuard.record(BIZ, key, fingerprint, row.getId(), companyId, operator.getOperatorId());
            return String.valueOf(row.getId());
        }
        if (ST_TERMINATED.equals(existing.getStatus())) {
            throw new ServiceException("该物品与供应商的关联已终止；唯一键限制下不能重建同对关联（文档 SV-E08 与表约束冲突，见交付报告）");
        }
        ItemSupplier patch = new ItemSupplier();
        patch.setId(existing.getId());
        patch.setQuotedPrice(quotation.getQuotedPrice());
        patch.setItemQtyPerSupplierUnit(factor);
        patch.setPriceType("QUOTE");
        patch.setSourceQuotationId(quotation.getId());
        patch.setTaxRate(quotation.getTaxRate());
        patch.setLeadTimeDays(quotation.getLeadTimeDays());
        if (!StringUtils.hasText(existing.getSupplierUnitCode())) {
            patch.setSupplierUnitCode(quotation.getUnitCode());
        }
        if (StringUtils.hasText(quotation.getCurrencyCode())) {
            patch.setCurrencyCode(quotation.getCurrencyCode());
        }
        patch.setEffectiveFrom(quotation.getValidFrom());
        patch.setEffectiveTo(quotation.getValidTo());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        linkageMapper.updateById(patch);
        idempotencyGuard.record(BIZ, key, fingerprint, existing.getId(), companyId, operator.getOperatorId());
        return String.valueOf(existing.getId());
    }

    // ------------------------------------------------------------ 内部件

    /** 状态原子流转（CAS）：0 行 = 状态被并发变更；成功后按标志位重排默认/优选。外层方法已开事务。 */
    void transitionStatus(Long companyId, ItemSupplier current, String fromStatus, String toStatus,
                          String actionCode, OperatorContext operator, String idempotencyKey,
                          String fingerprint, String reason) {
        int rows = linkageMapper.updateStatus(companyId, current.getId(), fromStatus, toStatus,
                operator.getOperatorId());
        if (rows == 0) {
            throw new ServiceException("状态已变更（当前非「" + statusLabel(fromStatus) + "」），请刷新后重试");
        }
        if (ST_ACTIVE.equals(toStatus)) {
            demoteCompetitors(current, current.getIsDefault(), current.getIsPreferred());
            auditTrail.logReview(companyId, BIZ, current.getId(), "ITEM-" + current.getItemId(),
                    "CONFIRM", fromStatus, toStatus, operator, reason, null);
        }
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, toStatus, actionCode, operator, reason);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    /** is_default / is_preferred 同物品唯一：转正或编辑时让位其余 ACTIVE 记录。 */
    private void demoteCompetitors(ItemSupplier current, Integer isDefault, Integer isPreferred) {
        if (Integer.valueOf(1).equals(isDefault)) {
            linkageMapper.demoteOthersDefault(current.getCompanyId(), current.getItemId(), current.getSupplierId());
        }
        if (Integer.valueOf(1).equals(isPreferred)) {
            linkageMapper.demoteOthersPreferred(current.getCompanyId(), current.getItemId(), current.getSupplierId());
        }
    }

    private ItemSupplier requireLinkage(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或关联ID");
        }
        ItemSupplier current = linkageMapper.selectOne(Wrappers.<ItemSupplier>lambdaQuery()
                .eq(ItemSupplier::getId, id)
                .eq(ItemSupplier::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (current == null) {
            throw new ServiceException("物品供应商关联不存在或无权访问");
        }
        return current;
    }

    private ItemQuotation requireQuotation(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或报价ID");
        }
        ItemQuotation current = quotationMapper.selectOne(Wrappers.<ItemQuotation>lambdaQuery()
                .eq(ItemQuotation::getId, id)
                .eq(ItemQuotation::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (current == null) {
            throw new ServiceException("报价记录不存在或无权访问");
        }
        return current;
    }

    private Item requireActiveItem(Long companyId, Long itemId) {
        Item item = requireItemExists(companyId, itemId);
        if (!ItemRules.STATUS_ACTIVE.equals(item.getStatus())) {
            throw new ServiceException("物品 " + item.getItemName() + " 当前为"
                    + statusLabel(item.getStatus()) + "，不能建立或确认供货关联（SV-E02）");
        }
        return item;
    }

    private Item requireItemExists(Long companyId, Long itemId) {
        Item item = itemMapper.selectOne(Wrappers.<Item>lambdaQuery()
                .eq(Item::getId, itemId)
                .eq(Item::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (item == null) {
            throw new ServiceException("物品不存在或无权访问");
        }
        return item;
    }

    /** 供应商主数据校验（SV-E03）：网关未接入 fail-closed，与服务商档案同口径。 */
    private SupplierSnapshot requireSupplier(Long companyId, Long supplierId) {
        SupplierGateway gateway = supplierGatewayProvider.getIfAvailable();
        if (gateway == null) {
            throw new ServiceException("供应商模块接口尚未接入，暂不能新建供货关联或登记报价");
        }
        SupplierSnapshot supplier = gateway.getSupplier(companyId, supplierId);
        if (supplier == null || !supplier.isActive()) {
            throw new ServiceException("供应商不存在、不属于当前公司或已停用");
        }
        return supplier;
    }

    private Map<Long, Item> loadItems(List<ItemSupplier> rows) {
        Set<Long> ids = new HashSet<>();
        for (ItemSupplier row : rows) {
            if (row.getItemId() != null) {
                ids.add(row.getItemId());
            }
        }
        Map<Long, Item> map = new HashMap<>();
        if (ids.isEmpty()) {
            return map;
        }
        for (Item item : itemMapper.selectBatchIds(ids)) {
            map.put(item.getId(), item);
        }
        return map;
    }

    private ItemSupplierVO toVO(ItemSupplier row, Item item) {
        ItemSupplierVO vo = new ItemSupplierVO();
        vo.setId(strObj(row.getId()));
        vo.setCompanyId(strObj(row.getCompanyId()));
        vo.setItemId(strObj(row.getItemId()));
        if (item != null) {
            vo.setItemCode(item.getItemCode());
            vo.setItemName(item.getItemName());
        }
        vo.setSupplierId(strObj(row.getSupplierId()));
        SupplierGateway gateway = supplierGatewayProvider.getIfAvailable();
        if (gateway != null) {
            SupplierSnapshot snapshot = gateway.getSupplier(row.getCompanyId(), row.getSupplierId());
            if (snapshot != null) {
                vo.setSupplierCode(snapshot.getSupplierCode());
                vo.setSupplierName(snapshot.getSupplierName());
            }
        }
        vo.setSupplierItemCode(row.getSupplierItemCode());
        vo.setSupplierItemName(row.getSupplierItemName());
        vo.setQuotedPrice(dec(row.getQuotedPrice()));
        vo.setItemQtyPerSupplierUnit(dec(row.getItemQtyPerSupplierUnit()));
        vo.setSupplierUnitCode(row.getSupplierUnitCode());
        vo.setContractPrice(dec(row.getContractPrice()));
        vo.setTaxRate(dec(row.getTaxRate()));
        vo.setPriceType(row.getPriceType());
        vo.setSourceQuotationId(strObj(row.getSourceQuotationId()));
        vo.setIsDefault(row.getIsDefault());
        vo.setIsPreferred(row.getIsPreferred());
        vo.setCurrencyCode(row.getCurrencyCode());
        vo.setLeadTimeDays(row.getLeadTimeDays());
        vo.setStatus(row.getStatus());
        vo.setEffectiveFrom(date(row.getEffectiveFrom()));
        vo.setEffectiveTo(date(row.getEffectiveTo()));
        vo.setTerminatedAt(time(row.getTerminatedAt()));
        vo.setTerminateReason(row.getTerminateReason());
        vo.setRemark(row.getRemark());
        vo.setCreatedBy(strObj(row.getCreatedBy()));
        vo.setCreatedAt(time(row.getCreatedAt()));
        vo.setUpdatedBy(strObj(row.getUpdatedBy()));
        vo.setUpdatedAt(time(row.getUpdatedAt()));
        vo.setAvailableActions(actions(row.getStatus()));
        return vo;
    }

    /** 动作矩阵：CLOSE 即「终止」（SupplyActions 无 TERMINATE 常量，映射已在交付报告说明）。 */
    private static List<String> actions(String status) {
        if (ST_PENDING.equals(status)) {
            return Arrays.asList(SupplyActions.EDIT, SupplyActions.CONFIRM, SupplyActions.CLOSE);
        }
        if (ST_ACTIVE.equals(status)) {
            return Arrays.asList(SupplyActions.EDIT, SupplyActions.SUSPEND, SupplyActions.CLOSE);
        }
        if (ST_SUSPENDED.equals(status)) {
            return Arrays.asList(SupplyActions.EDIT, SupplyActions.RESUME, SupplyActions.CLOSE);
        }
        return new ArrayList<>();
    }

    private ItemQuotationVO toQuotationVO(ItemQuotation row) {
        ItemQuotationVO vo = new ItemQuotationVO();
        vo.setId(strObj(row.getId()));
        vo.setCompanyId(strObj(row.getCompanyId()));
        vo.setQuotationNo(row.getQuotationNo());
        vo.setItemId(strObj(row.getItemId()));
        vo.setItemCode(row.getItemCodeSnapshot());
        vo.setSupplierId(strObj(row.getSupplierId()));
        vo.setSupplierName(row.getSupplierNameSnapshot());
        vo.setUnitCode(row.getUnitCode());
        vo.setQuotedPrice(dec(row.getQuotedPrice()));
        vo.setCurrencyCode(row.getCurrencyCode());
        vo.setMinOrderQty(dec(row.getMinOrderQty()));
        vo.setTaxRate(dec(row.getTaxRate()));
        vo.setLeadTimeDays(row.getLeadTimeDays());
        vo.setValidFrom(date(row.getValidFrom()));
        vo.setValidTo(date(row.getValidTo()));
        vo.setSourceType(row.getSourceType());
        vo.setIsConfirmed(row.getIsConfirmed());
        vo.setIsVoid(row.getIsVoid());
        vo.setVoidReason(row.getVoidReason());
        vo.setIsCorrected(row.getIsCorrected());
        vo.setCorrectedFromId(strObj(row.getCorrectedFromId()));
        vo.setCorrectReason(row.getCorrectReason());
        vo.setAttachmentRefs(row.getAttachmentRefs());
        vo.setRemark(row.getRemark());
        vo.setCreatedBy(strObj(row.getCreatedBy()));
        vo.setCreatedAt(time(row.getCreatedAt()));
        vo.setVersion(row.getVersionNo());
        // §5.3 单一口径：valid_to>=今天 且 已确认、未作废、未被更正
        LocalDate today = LocalDate.now();
        boolean toOk = row.getValidTo() != null && !row.getValidTo().isBefore(today);
        boolean statusOk = Integer.valueOf(1).equals(row.getIsConfirmed())
                && !Integer.valueOf(1).equals(row.getIsVoid())
                && !Integer.valueOf(1).equals(row.getIsCorrected());
        vo.setCurrentEffective(toOk && statusOk);
        vo.setExpired(row.getValidTo() != null && row.getValidTo().isBefore(today));
        return vo;
    }

    private static String statusLabel(String itemStatus) {
        if (ST_PENDING.equals(itemStatus)) {
            return "待确认";
        }
        if (ST_SUSPENDED.equals(itemStatus)) {
            return "暂停";
        }
        if (ST_TERMINATED.equals(itemStatus)) {
            return "终止";
        }
        if (ItemRules.STATUS_PENDING_CONFIRM.equals(itemStatus)) {
            return "待确认";
        }
        if (ItemRules.STATUS_DRAFT.equals(itemStatus)) {
            return "草稿";
        }
        return itemStatus;
    }

    private BigDecimal requireFactor(BigDecimal value) {
        if (value == null) {
            throw new ServiceException("请填写换算系数（1 供应商单位 = N 物品单位）");
        }
        if (value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("换算系数必须大于 0（SV-E04）");
        }
        return value;
    }

    private static void assertFlags(Integer isDefault, Integer isPreferred) {
        for (Integer flag : new Integer[]{isDefault, isPreferred}) {
            if (flag != null && flag != 0 && flag != 1) {
                throw new ServiceException("默认/优选标志仅支持 0/1");
            }
        }
    }

    private static String assertPriceType(String value) {
        String type = value.trim().toUpperCase();
        if (!PRICE_TYPES.contains(type)) {
            throw new ServiceException("价格类型仅支持 CONTRACT/QUOTE/HISTORY");
        }
        return type;
    }

    private static void validateLinkageDates(ItemSupplierUpsertRequest request) {
        LocalDate from = parseDate(request.getEffectiveFrom(), "生效开始日期");
        LocalDate to = parseDate(request.getEffectiveTo(), "生效结束日期");
        if (from != null && to != null && to.isBefore(from)) {
            throw new ServiceException("生效结束日期不能早于开始日期");
        }
    }

    /** attachment_refs 为 JSON 数组字符串：入口只做形态约束（与请购附件口径一致）。 */
    private static String normalizeAttachmentRefs(String value) {
        String trimmed = trimToNull(value, 4000, "附件引用");
        if (trimmed == null) {
            return null;
        }
        if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
            throw new ServiceException("附件引用需为 JSON 数组字符串");
        }
        return trimmed;
    }

    private static LocalDate parseDate(String value, String label) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception ex) {
            throw new ServiceException(label + "格式需为 yyyy-MM-dd");
        }
    }

    private static BigDecimal requirePositive(BigDecimal value, String label) {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException(label + "必须大于 0");
        }
        return value;
    }

    private static BigDecimal requireNotNegative(BigDecimal value, String label) {
        if (value != null && value.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException(label + "不能为负数");
        }
        return value;
    }

    private static String requireText(String value, String label, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException(label + "不能为空");
        }
        return trimToNull(value, maxLength, label);
    }

    private static String trimToNull(String value, int maxLength, String label) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ServiceException(label + "超长，最多 " + maxLength + " 字符");
        }
        return trimmed;
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Integer value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String strObj(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String decStr(BigDecimal value) {
        return value == null ? "" : value.toPlainString();
    }

    private static String dec(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static String date(LocalDate value) {
        return value == null ? null : value.toString();
    }

    private static String time(LocalDateTime value) {
        return value == null ? null : value.toString().replace('T', ' ');
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String nvl(String value) {
        return value == null ? "" : value;
    }
}
