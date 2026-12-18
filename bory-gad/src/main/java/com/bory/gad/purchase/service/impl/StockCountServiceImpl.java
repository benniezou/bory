package com.bory.gad.purchase.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.StockBalance;
import com.bory.gad.purchase.domain.StockCount;
import com.bory.gad.purchase.domain.StockCountLine;
import com.bory.gad.purchase.dto.StockCountEntryItem;
import com.bory.gad.purchase.dto.StockCountEntryRequest;
import com.bory.gad.purchase.dto.StockCountQuery;
import com.bory.gad.purchase.dto.StockCountRecountItem;
import com.bory.gad.purchase.dto.StockCountRecountRequest;
import com.bory.gad.purchase.dto.StockCountReleaseRequest;
import com.bory.gad.purchase.dto.StockCountUpsertRequest;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockCountLineMapper;
import com.bory.gad.purchase.mapper.StockCountMapper;
import com.bory.gad.purchase.service.StockCountService;
import com.bory.gad.purchase.vo.StockCountLineVO;
import com.bory.gad.purchase.vo.StockCountVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 库存盘点编排（GAD-02.2.5 冻结口径）。
 *
 * <p>状态机：DRAFT → RELEASED（生成账面快照）→ COUNTING（录入/复盘）→ SUBMITTED → APPROVED/REJECTED
 * → POSTED（盘盈盘亏过账）；无差异行不过账。盲盘阶段无「查看账面」权限时服务端裁剪 bookQty/differenceQty。
 */
@Service
public class StockCountServiceImpl implements StockCountService {

    private static final Logger log = LoggerFactory.getLogger(StockCountServiceImpl.class);

    private static final String BIZ = StockCountTxService.BIZ;

    private static final List<String> COUNT_TYPES = Arrays.asList(
            StockCount.TYPE_PERIODIC, StockCount.TYPE_TEMPORARY, StockCount.TYPE_SPOT);

    private static final List<String> COUNT_SCOPES = Arrays.asList(
            StockCount.SCOPE_COMPANY, StockCount.SCOPE_LOCATION, StockCount.SCOPE_CATEGORY, StockCount.SCOPE_ITEM);

    private final StockCountMapper countMapper;

    private final StockCountLineMapper lineMapper;

    private final StockBalanceMapper balanceMapper;

    private final ItemMapper itemMapper;

    private final StockCountTxService txService;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public StockCountServiceImpl(StockCountMapper countMapper, StockCountLineMapper lineMapper,
                                 StockBalanceMapper balanceMapper, ItemMapper itemMapper,
                                 StockCountTxService txService, IdempotencyGuard idempotencyGuard,
                                 CompanyScopeResolver companyScopeResolver,
                                 BusinessNumberGenerator numberGenerator) {
        this.countMapper = countMapper;
        this.lineMapper = lineMapper;
        this.balanceMapper = balanceMapper;
        this.itemMapper = itemMapper;
        this.txService = txService;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<StockCountVO> page(StockCountQuery query) {
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<StockCount> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<StockCount>lambdaQuery()
                .eq(StockCount::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getStatus()), StockCount::getStatus, trim(query.getStatus()))
                .eq(StringUtils.hasText(query.getCountType()), StockCount::getCountType, trim(query.getCountType()))
                .eq(StringUtils.hasText(query.getCountScope()), StockCount::getCountScope, trim(query.getCountScope()))
                .eq(query.getLocationId() != null, StockCount::getLocationId, query.getLocationId())
                .eq(query.getOwnerId() != null, StockCount::getOwnerId, query.getOwnerId())
                .ge(query.getBeginDate() != null, StockCount::getPlannedAt, query.getBeginDate())
                .le(query.getEndDate() != null, StockCount::getPlannedAt, query.getEndDate())
                .orderByDesc(StockCount::getCreatedAt)
                .orderByDesc(StockCount::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(StockCount::getCountNo, kw).or().like(StockCount::getRemark, kw));
        }
        IPage<StockCount> source = countMapper.selectPage(page, wrapper);
        Page<StockCountVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        OperatorContext operator = OperatorContext.current();
        result.setRecords(source.getRecords().stream()
                .map(count -> toVO(count, null, null, operator))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public StockCountVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockCount count = require(company, id);
        List<StockCountLine> lines = listLines(id);
        Map<Long, Item> items = loadItems(lines);
        return toVO(count, lines, items, OperatorContext.current());
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockCount count = require(company, id);
        return actionsOf(count, listLines(id), OperatorContext.current());
    }

    // ------------------------------------------------------------ 写动作

    @Override
    public String create(StockCountUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint("CREATE", companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        StockCount count = new StockCount();
        applyHeader(count, request, companyId, operator);
        count.setCountNo(numberGenerator.next(StockCountTxService.NUMBER_BIZ, null));
        count.setStatus(StockCount.STATUS_DRAFT);
        return String.valueOf(txService.create(count, operator, key, fingerprint, "CREATE"));
    }

    @Override
    public void update(StockCountUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockCount current = require(companyId, request.getId());
        if (!StockCount.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿盘点单可修改，当前状态：" + current.getStatus());
        }
        String fingerprint = fingerprint("UPDATE", companyId, current.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockCount patch = new StockCount();
        applyHeader(patch, request, companyId, operator);
        patch.setId(current.getId());
        patch.setCountNo(current.getCountNo());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.update(companyId, patch, operator, key, fingerprint);
    }

    /** 发布：DRAFT → RELEASED，按盘点范围锁定账面快照明细。 */
    @Override
    public void release(Long companyIdRaw, Long id, StockCountReleaseRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockCount current = require(companyId, id);
        if (!StockCount.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿盘点单可发布，当前状态：" + current.getStatus());
        }
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, "RELEASE", str(companyId), str(id)));
        if (request != null && request.getItemIds() != null) {
            request.getItemIds().stream().filter(Objects::nonNull).map(String::valueOf).sorted()
                    .forEach(parts::add);
        }
        String fingerprint = RequestFingerprint.of(parts);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        List<StockCountLine> lines = buildReleaseLines(companyId, current, request);
        txService.release(companyId, current, lines, operator, key, fingerprint);
    }

    @Override
    public void start(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockCount current = require(companyId, id);
        if (!StockCount.STATUS_RELEASED.equals(current.getStatus())) {
            throw new ServiceException("仅已发布的盘点单可开始盘点，当前状态：" + current.getStatus());
        }
        String fingerprint = fingerprint("START", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockCount patch = new StockCount();
        patch.setStatus(StockCount.STATUS_COUNTING);
        patch.setCountNo(current.getCountNo());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, StockCount.STATUS_RELEASED, patch, SupplyActions.START,
                null, null, null, operator, key, fingerprint);
    }

    @Override
    public void entry(Long companyIdRaw, Long id, StockCountEntryRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockCount current = require(companyId, id);
        if (!StockCount.STATUS_RELEASED.equals(current.getStatus())
                && !StockCount.STATUS_COUNTING.equals(current.getStatus())) {
            throw new ServiceException("仅已发布或盘点中的盘点单可录入实盘数量，当前状态：" + current.getStatus());
        }
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new ServiceException("请至少填写一行录入明细");
        }
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, "ENTRY", str(companyId), str(id)));
        for (StockCountEntryItem item : request.getItems()) {
            parts.add(item == null ? "" : str(item.getLineId()));
            parts.add(item == null ? "" : str(item.getCountedQty()));
            parts.add(item == null ? "" : trim(item.getDifferenceReason()));
        }
        String fingerprint = RequestFingerprint.of(parts);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.entry(companyId, current, request.getItems(), operator, key, fingerprint);
    }

    @Override
    public void recount(Long companyIdRaw, Long id, StockCountRecountRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockCount current = require(companyId, id);
        if (!StockCount.STATUS_COUNTING.equals(current.getStatus())) {
            throw new ServiceException("仅盘点中的盘点单可复盘，当前状态：" + current.getStatus());
        }
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new ServiceException("请至少填写一行复盘明细");
        }
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, "RECOUNT", str(companyId), str(id)));
        for (StockCountRecountItem item : request.getItems()) {
            parts.add(item == null ? "" : str(item.getLineId()));
            parts.add(item == null ? "" : str(item.getRecountQty()));
            parts.add(item == null ? "" : trim(item.getDifferenceReason()));
        }
        String fingerprint = RequestFingerprint.of(parts);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.recount(companyId, current, request.getItems(), operator, key, fingerprint);
    }

    @Override
    public void submit(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockCount current = require(companyId, id);
        if (!StockCount.STATUS_COUNTING.equals(current.getStatus())) {
            throw new ServiceException("仅盘点中的盘点单可提交，当前状态：" + current.getStatus());
        }
        String fingerprint = fingerprint("SUBMIT", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.submit(companyId, current, operator, key, fingerprint);
    }

    @Override
    public void approve(Long companyIdRaw, Long id, String comment, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockCount current = require(companyId, id);
        if (!StockCount.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交的盘点单可审批，当前状态：" + current.getStatus());
        }
        assertNotSelfReview(current, listLines(id), operator, "审批");
        String fingerprint = fingerprint("APPROVE", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockCount patch = new StockCount();
        patch.setStatus(StockCount.STATUS_APPROVED);
        patch.setCountNo(current.getCountNo());
        patch.setReviewResult(StockCount.REVIEW_APPROVED);
        patch.setReviewerId(operator.getOperatorId());
        patch.setReviewedAt(LocalDateTime.now());
        patch.setReviewComment(trimToNull(comment, 500));
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, StockCount.STATUS_SUBMITTED, patch, SupplyActions.CONFIRM,
                current.getReviewResult(), StockCount.REVIEW_APPROVED, trimToNull(comment, 500),
                operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockCount current = require(companyId, id);
        if (!StockCount.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交的盘点单可驳回，当前状态：" + current.getStatus());
        }
        assertNotSelfReview(current, listLines(id), operator, "驳回");
        String text = requireText(reason, "驳回原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REJECT", str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockCount patch = new StockCount();
        patch.setStatus(StockCount.STATUS_REJECTED);
        patch.setCountNo(current.getCountNo());
        patch.setReviewResult(StockCount.REVIEW_REJECTED);
        patch.setReviewerId(operator.getOperatorId());
        patch.setReviewedAt(LocalDateTime.now());
        patch.setReviewComment(text);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, StockCount.STATUS_SUBMITTED, patch, SupplyActions.REJECT,
                current.getReviewResult(), StockCount.REVIEW_REJECTED, text, operator, key, fingerprint);
    }

    /** 过账：过账人不得是负责人/制单人/提交人/审核人/计数人/复盘人。 */
    @Override
    public void post(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockCount current = require(companyId, id);
        if (!StockCount.STATUS_APPROVED.equals(current.getStatus())) {
            throw new ServiceException("仅审批通过的盘点单可过账，当前状态：" + current.getStatus());
        }
        assertCanPost(current, listLines(id), operator);
        String fingerprint = fingerprint("POST", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.post(companyId, current, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockCount current = require(companyId, id);
        String status = current.getStatus();
        boolean cancellable = StockCount.STATUS_DRAFT.equals(status) || StockCount.STATUS_RELEASED.equals(status)
                || StockCount.STATUS_COUNTING.equals(status) || StockCount.STATUS_SUBMITTED.equals(status)
                || StockCount.STATUS_REJECTED.equals(status) || StockCount.STATUS_APPROVED.equals(status);
        if (!cancellable) {
            throw new ServiceException("已过账的盘点单不能取消；当前状态：" + status);
        }
        String text = requireText(reason, "取消原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CANCEL", str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockCount patch = new StockCount();
        patch.setStatus(StockCount.STATUS_CANCELLED);
        patch.setCountNo(current.getCountNo());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, status, patch, SupplyActions.CANCEL,
                null, null, text, operator, key, fingerprint);
    }

    @Override
    public void remove(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockCount current = require(companyId, id);
        if (!StockCount.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿盘点单可删除；已发布的请改用取消");
        }
        String fingerprint = fingerprint("REMOVE", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.remove(companyId, current, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private void applyHeader(StockCount count, StockCountUpsertRequest request, Long companyId,
                             OperatorContext operator) {
        String type = StringUtils.hasText(request.getCountType())
                ? request.getCountType().trim() : StockCount.TYPE_TEMPORARY;
        if (!COUNT_TYPES.contains(type)) {
            throw new ServiceException("盘点类型仅支持 PERIODIC/TEMPORARY/SPOT");
        }
        String scope = StringUtils.hasText(request.getCountScope())
                ? request.getCountScope().trim() : StockCount.SCOPE_LOCATION;
        if (!COUNT_SCOPES.contains(scope)) {
            throw new ServiceException("盘点范围仅支持 COMPANY/LOCATION/CATEGORY/ITEM");
        }
        if (StockCount.SCOPE_LOCATION.equals(scope) && request.getLocationId() == null) {
            throw new ServiceException("按仓位盘点必须指定仓位");
        }
        if (StockCount.SCOPE_CATEGORY.equals(scope) && request.getCategoryId() == null) {
            throw new ServiceException("按物品分类盘点必须指定分类");
        }
        Integer freezeStock = request.getFreezeStock() == null ? 1 : request.getFreezeStock();
        if (!Integer.valueOf(0).equals(freezeStock) && !Integer.valueOf(1).equals(freezeStock)) {
            throw new ServiceException("盘点冻结标识仅支持 0 或 1");
        }
        count.setCompanyId(companyId);
        count.setCountType(type);
        count.setCountScope(scope);
        count.setLocationId(request.getLocationId());
        count.setCategoryId(request.getCategoryId());
        count.setPlannedAt(request.getPlannedAt() == null ? LocalDateTime.now() : request.getPlannedAt());
        count.setFreezeStock(freezeStock);
        count.setOwnerId(request.getOwnerId() != null ? request.getOwnerId() : operator.getOperatorId());
        count.setRemark(trimToNull(request.getRemark(), 500));
    }

    /** 发布快照：按盘点范围从余额表生成明细行（跳过 location_id 为空的余额）。 */
    private List<StockCountLine> buildReleaseLines(Long companyId, StockCount count,
                                                   StockCountReleaseRequest request) {
        var wrapper = Wrappers.<StockBalance>lambdaQuery()
                .eq(StockBalance::getCompanyId, companyId)
                .isNotNull(StockBalance::getLocationId);
        String scope = count.getCountScope();
        if (StockCount.SCOPE_LOCATION.equals(scope)) {
            wrapper.eq(StockBalance::getLocationId, count.getLocationId());
        } else if (StockCount.SCOPE_CATEGORY.equals(scope)) {
            List<Long> itemIds = itemMapper.selectList(Wrappers.<Item>lambdaQuery()
                            .eq(Item::getCompanyId, companyId)
                            .eq(Item::getCategoryId, count.getCategoryId()))
                    .stream().map(Item::getId).collect(Collectors.toList());
            if (itemIds.isEmpty()) {
                throw new ServiceException("盘点范围内该分类下没有可用物品");
            }
            wrapper.in(StockBalance::getItemId, itemIds);
        } else if (StockCount.SCOPE_ITEM.equals(scope)) {
            if (request == null || request.getItemIds() == null || request.getItemIds().isEmpty()) {
                throw new ServiceException("按物品盘点时必须在发布请求中指定 itemIds");
            }
            List<Long> itemIds = request.getItemIds().stream().filter(Objects::nonNull).distinct()
                    .collect(Collectors.toList());
            if (itemIds.isEmpty()) {
                throw new ServiceException("按物品盘点时必须在发布请求中指定 itemIds");
            }
            List<Item> items = itemMapper.selectList(Wrappers.<Item>lambdaQuery()
                    .eq(Item::getCompanyId, companyId)
                    .in(Item::getId, itemIds));
            if (items.size() != itemIds.size()) {
                throw new ServiceException("存在不属于本公司的物品，不能发布盘点");
            }
            wrapper.in(StockBalance::getItemId, itemIds);
        }
        wrapper.orderByAsc(StockBalance::getItemId)
                .orderByAsc(StockBalance::getLocationId)
                .orderByAsc(StockBalance::getId);
        List<StockBalance> balances = balanceMapper.selectList(wrapper);
        if (balances.isEmpty()) {
            throw new ServiceException("盘点范围内没有可盘点的库存余额");
        }
        List<StockCountLine> lines = new ArrayList<>(balances.size());
        int no = 1;
        for (StockBalance balance : balances) {
            StockCountLine line = new StockCountLine();
            line.setLineNo(no++);
            line.setItemId(balance.getItemId());
            line.setLocationId(balance.getLocationId());
            line.setLotNo(balance.getLotNo());
            line.setUnitCode(balance.getUnitCode());
            line.setBookQty(balance.getOnHandQty() == null ? BigDecimal.ZERO : balance.getOnHandQty());
            line.setLineStatus(StockCountLine.LINE_PENDING);
            lines.add(line);
        }
        return lines;
    }

    private void assertNotSelfReview(StockCount current, List<StockCountLine> lines, OperatorContext operator,
                                     String action) {
        Long op = operator.getOperatorId();
        if (Objects.equals(current.getOwnerId(), op) || Objects.equals(current.getCreatedBy(), op)
                || Objects.equals(current.getSubmittedBy(), op)) {
            throw new ServiceException("不能由盘点负责人/制单人/提交人本人" + action + "，请交由他人处理");
        }
        for (StockCountLine line : lines) {
            if (Objects.equals(line.getCounterId(), op) || Objects.equals(line.getRecounterId(), op)) {
                throw new ServiceException("参与本盘点单计数/复盘的人员不能" + action + "，请交由他人处理");
            }
        }
    }

    private void assertCanPost(StockCount current, List<StockCountLine> lines, OperatorContext operator) {
        Long op = operator.getOperatorId();
        if (Objects.equals(current.getOwnerId(), op) || Objects.equals(current.getCreatedBy(), op)
                || Objects.equals(current.getSubmittedBy(), op) || Objects.equals(current.getReviewerId(), op)) {
            throw new ServiceException("过账人不能是盘点负责人、制单人、提交人或审核人本人，请由其他人员过账");
        }
        for (StockCountLine line : lines) {
            if (Objects.equals(line.getCounterId(), op) || Objects.equals(line.getRecounterId(), op)) {
                throw new ServiceException("参与本盘点单计数/复盘的人员不能过账，请交由他人处理");
            }
        }
    }

    private boolean canViewBook() {
        try {
            return SecurityUtils.hasPermi(SupplyPermissions.COUNT_VIEW_BOOK);
        } catch (Exception ex) {
            log.warn("库存盘点查看账面权限校验异常，按无权限处理: permission={}",
                    SupplyPermissions.COUNT_VIEW_BOOK, ex);
            return false;
        }
    }

    private List<StockCountLine> listLines(Long countId) {
        return lineMapper.selectList(Wrappers.<StockCountLine>lambdaQuery()
                .eq(StockCountLine::getCountId, countId)
                .orderByAsc(StockCountLine::getLineNo));
    }

    private Map<Long, Item> loadItems(List<StockCountLine> lines) {
        Map<Long, Item> items = new HashMap<>();
        if (lines == null || lines.isEmpty()) {
            return items;
        }
        List<Long> ids = lines.stream().map(StockCountLine::getItemId).filter(Objects::nonNull)
                .distinct().collect(Collectors.toList());
        if (!ids.isEmpty()) {
            for (Item item : itemMapper.selectBatchIds(ids)) {
                items.put(item.getId(), item);
            }
        }
        return items;
    }

    private List<String> actionsOf(StockCount count, List<StockCountLine> lines, OperatorContext operator) {
        List<String> actions = new ArrayList<>();
        Long op = operator.getOperatorId();
        boolean self = Objects.equals(count.getOwnerId(), op) || Objects.equals(count.getCreatedBy(), op);
        boolean participated = lines.stream().anyMatch(line -> Objects.equals(line.getCounterId(), op)
                || Objects.equals(line.getRecounterId(), op));
        String status = count.getStatus();
        if (StockCount.STATUS_DRAFT.equals(status)) {
            actions.addAll(Arrays.asList(SupplyActions.EDIT, SupplyActions.RELEASE,
                    SupplyActions.CANCEL, SupplyActions.REMOVE));
        } else if (StockCount.STATUS_RELEASED.equals(status)) {
            actions.addAll(Arrays.asList(SupplyActions.START, SupplyActions.ENTRY, SupplyActions.CANCEL));
        } else if (StockCount.STATUS_COUNTING.equals(status)) {
            actions.addAll(Arrays.asList(SupplyActions.ENTRY, SupplyActions.RECOUNT,
                    SupplyActions.SUBMIT, SupplyActions.CANCEL));
        } else if (StockCount.STATUS_SUBMITTED.equals(status)) {
            if (!self && !participated && !Objects.equals(count.getSubmittedBy(), op)) {
                actions.addAll(Arrays.asList(SupplyActions.CONFIRM, SupplyActions.REJECT));
            }
            actions.add(SupplyActions.CANCEL);
        } else if (StockCount.STATUS_APPROVED.equals(status)) {
            if (!self && !participated && !Objects.equals(count.getSubmittedBy(), op)
                    && !Objects.equals(count.getReviewerId(), op)) {
                actions.add(SupplyActions.POST);
            }
            actions.add(SupplyActions.CANCEL);
        } else if (StockCount.STATUS_REJECTED.equals(status)) {
            actions.add(SupplyActions.CANCEL);
        } else {
            actions.add(SupplyActions.VIEW);
        }
        return actions;
    }

    private StockCountVO toVO(StockCount count, List<StockCountLine> lines, Map<Long, Item> items,
                              OperatorContext operator) {
        boolean blind = (StockCount.STATUS_RELEASED.equals(count.getStatus())
                || StockCount.STATUS_COUNTING.equals(count.getStatus())) && !canViewBook();
        StockCountVO vo = new StockCountVO();
        vo.setId(String.valueOf(count.getId()));
        vo.setCompanyId(String.valueOf(count.getCompanyId()));
        vo.setCountNo(count.getCountNo());
        vo.setCountType(count.getCountType());
        vo.setCountScope(count.getCountScope());
        vo.setLocationId(id(count.getLocationId()));
        vo.setCategoryId(id(count.getCategoryId()));
        vo.setPlannedAt(dateTime(count.getPlannedAt()));
        vo.setSnapshotAt(dateTime(count.getSnapshotAt()));
        vo.setStatus(count.getStatus());
        vo.setFreezeStock(count.getFreezeStock());
        vo.setOwnerId(id(count.getOwnerId()));
        vo.setSubmittedBy(id(count.getSubmittedBy()));
        vo.setSubmittedAt(dateTime(count.getSubmittedAt()));
        vo.setReviewerId(id(count.getReviewerId()));
        vo.setReviewedAt(dateTime(count.getReviewedAt()));
        vo.setReviewResult(count.getReviewResult());
        vo.setReviewComment(count.getReviewComment());
        vo.setPostedAt(dateTime(count.getPostedAt()));
        vo.setRemark(count.getRemark());
        vo.setCreatedBy(id(count.getCreatedBy()));
        vo.setCreatedAt(dateTime(count.getCreatedAt()));
        vo.setUpdatedAt(dateTime(count.getUpdatedAt()));
        vo.setAvailableActions(actionsOf(count, lines == null ? List.of() : lines, operator));
        if (lines != null) {
            vo.setLines(lines.stream()
                    .map(line -> toLineVO(line, items == null ? null : items.get(line.getItemId()), blind))
                    .collect(Collectors.toList()));
        }
        return vo;
    }

    private StockCountLineVO toLineVO(StockCountLine line, Item item, boolean blind) {
        StockCountLineVO vo = new StockCountLineVO();
        vo.setId(String.valueOf(line.getId()));
        vo.setCountId(id(line.getCountId()));
        vo.setLineNo(line.getLineNo());
        vo.setItemId(id(line.getItemId()));
        if (item != null) {
            vo.setItemCode(item.getItemCode());
            vo.setItemName(item.getItemName());
        }
        vo.setLocationId(id(line.getLocationId()));
        vo.setLotNo(line.getLotNo());
        vo.setUnitCode(line.getUnitCode());
        vo.setBookQty(blind ? null : decimal(line.getBookQty()));
        vo.setCountedQty(decimal(line.getCountedQty()));
        vo.setDifferenceQty(blind ? null : decimal(line.getDifferenceQty()));
        vo.setDifferenceReason(line.getDifferenceReason());
        vo.setCounterId(id(line.getCounterId()));
        vo.setCountedAt(dateTime(line.getCountedAt()));
        vo.setRecountQty(decimal(line.getRecountQty()));
        vo.setRecounterId(id(line.getRecounterId()));
        vo.setRecountedAt(dateTime(line.getRecountedAt()));
        vo.setLineStatus(line.getLineStatus());
        return vo;
    }

    private StockCount require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少盘点单ID");
        }
        StockCount current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("盘点单不存在或无权访问");
        }
        return current;
    }

    private String fingerprint(String action, Long companyId, Long id, StockCountUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, action, str(companyId), str(id)));
        if (request != null) {
            parts.addAll(Arrays.asList(trim(request.getCountType()), trim(request.getCountScope()),
                    str(request.getLocationId()), str(request.getCategoryId()), str(request.getPlannedAt()),
                    str(request.getFreezeStock()), str(request.getOwnerId()), trim(request.getRemark())));
        }
        return RequestFingerprint.of(parts);
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String id(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String decimal(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static String dateTime(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Object value) {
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
}
