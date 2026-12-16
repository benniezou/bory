package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.StockBalance;
import com.bory.gad.purchase.domain.StockFreeze;
import com.bory.gad.purchase.dto.StockFreezeQuery;
import com.bory.gad.purchase.dto.StockFreezeUpsertRequest;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockFreezeMapper;
import com.bory.gad.purchase.service.StockFreezeService;
import com.bory.gad.purchase.vo.StockFreezeVO;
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
 * 库存冻结编排（GAD-02.2.6）。
 *
 * <p>冻结将可用量划入冻结量（现存不变）；解冻需由非冻结人独立复核；取消仅限冻结人本人取消自己的冻结。
 */
@Service
public class StockFreezeServiceImpl implements StockFreezeService {

    private static final String BIZ = StockFreezeTxService.BIZ;

    private static final List<String> SOURCE_TYPES = Arrays.asList(
            StockFreeze.SOURCE_COUNT, StockFreeze.SOURCE_QUALITY, StockFreeze.SOURCE_EXCEPTION,
            StockFreeze.SOURCE_MANUAL, StockFreeze.SOURCE_OTHER);

    private final StockFreezeMapper freezeMapper;

    private final ItemMapper itemMapper;

    private final StockBalanceMapper balanceMapper;

    private final StockFreezeTxService txService;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public StockFreezeServiceImpl(StockFreezeMapper freezeMapper, ItemMapper itemMapper,
                                  StockBalanceMapper balanceMapper, StockFreezeTxService txService,
                                  IdempotencyGuard idempotencyGuard,
                                  CompanyScopeResolver companyScopeResolver,
                                  BusinessNumberGenerator numberGenerator) {
        this.freezeMapper = freezeMapper;
        this.itemMapper = itemMapper;
        this.balanceMapper = balanceMapper;
        this.txService = txService;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<StockFreezeVO> page(StockFreezeQuery query) {
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<StockFreeze> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<StockFreeze>lambdaQuery()
                .eq(StockFreeze::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getStatus()), StockFreeze::getStatus, trim(query.getStatus()))
                .eq(StringUtils.hasText(query.getSourceType()), StockFreeze::getSourceType, trim(query.getSourceType()))
                .eq(query.getItemId() != null, StockFreeze::getItemId, query.getItemId())
                .eq(query.getLocationId() != null, StockFreeze::getLocationId, query.getLocationId())
                .ge(query.getBeginDate() != null, StockFreeze::getFrozenAt, query.getBeginDate())
                .le(query.getEndDate() != null, StockFreeze::getFrozenAt, query.getEndDate())
                .orderByDesc(StockFreeze::getCreatedAt)
                .orderByDesc(StockFreeze::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(StockFreeze::getFreezeNo, kw).or().like(StockFreeze::getFreezeReason, kw));
        }
        IPage<StockFreeze> source = freezeMapper.selectPage(page, wrapper);
        Page<StockFreezeVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        Map<Long, Item> items = loadItems(source.getRecords());
        OperatorContext operator = OperatorContext.current();
        result.setRecords(source.getRecords().stream()
                .map(freeze -> toVO(freeze, items.get(freeze.getItemId()), operator))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public StockFreezeVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockFreeze freeze = require(company, id);
        return toVO(freeze, findItem(freeze.getItemId()), OperatorContext.current());
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockFreeze freeze = require(company, id);
        return actionsOf(freeze, OperatorContext.current());
    }

    // ------------------------------------------------------------ 写动作

    @Override
    public String create(StockFreezeUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getItemId() == null) {
            throw new ServiceException("缺少物品ID");
        }
        if (request.getLocationId() == null) {
            throw new ServiceException("缺少冻结仓位ID");
        }
        if (request.getFreezeQty() == null || request.getFreezeQty().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("冻结数量必须大于 0");
        }
        String sourceType = StringUtils.hasText(request.getSourceType())
                ? request.getSourceType().trim() : StockFreeze.SOURCE_MANUAL;
        if (!SOURCE_TYPES.contains(sourceType)) {
            throw new ServiceException("冻结来源仅支持 COUNT/QUALITY/EXCEPTION/MANUAL/OTHER");
        }
        String lotNo = normalizeLot(request.getLotNo());
        String reason = requireText(request.getFreezeReason(), "冻结原因", 500);
        List<String> parts = Arrays.asList(BIZ, "CREATE", str(companyId), str(request.getItemId()),
                str(request.getLocationId()), lotNo, str(request.getFreezeQty()), sourceType,
                str(request.getSourceBusinessId()), reason);
        String fingerprint = RequestFingerprint.of(parts);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        Item item = itemMapper.selectOne(Wrappers.<Item>lambdaQuery()
                .eq(Item::getId, request.getItemId())
                .eq(Item::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (item == null) {
            throw new ServiceException("物品不存在或无权访问");
        }
        StockBalance balance = balanceMapper.selectByDimension(companyId, request.getItemId(),
                request.getLocationId(), lotNo);
        if (balance == null) {
            throw new ServiceException("该物品在所选仓位/批次无库存余额，不能冻结");
        }
        StockFreeze freeze = new StockFreeze();
        freeze.setCompanyId(companyId);
        freeze.setFreezeNo(numberGenerator.next("GAD_STOCK_FREEZE", null));
        freeze.setItemId(request.getItemId());
        freeze.setLocationId(request.getLocationId());
        freeze.setLotNo(lotNo);
        freeze.setFreezeQty(request.getFreezeQty());
        freeze.setSourceType(sourceType);
        freeze.setSourceBusinessId(request.getSourceBusinessId());
        freeze.setFreezeReason(reason);
        freeze.setStatus(StockFreeze.STATUS_FROZEN);
        return String.valueOf(txService.create(freeze, operator, key, fingerprint));
    }

    /** 解冻：须非冻结人本人复核。 */
    @Override
    public void release(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockFreeze current = require(companyId, id);
        if (!StockFreeze.STATUS_FROZEN.equals(current.getStatus())) {
            throw new ServiceException("仅冻结中的记录可解冻，当前状态：" + current.getStatus());
        }
        if (Objects.equals(current.getFrozenBy(), operator.getOperatorId())) {
            throw new ServiceException("冻结人不能自行解冻，请由他人复核解冻");
        }
        String text = requireText(reason, "解冻原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "RELEASE", str(companyId), str(id), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.release(companyId, current, text, operator, key, fingerprint);
    }

    /** 取消冻结：仅冻结人本人可取消自己的冻结。 */
    @Override
    public void cancel(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockFreeze current = require(companyId, id);
        if (!StockFreeze.STATUS_FROZEN.equals(current.getStatus())) {
            throw new ServiceException("仅冻结中的记录可取消，当前状态：" + current.getStatus());
        }
        if (!Objects.equals(current.getFrozenBy(), operator.getOperatorId())) {
            throw new ServiceException("仅冻结人本人可取消冻结，其他人员请走解冻流程");
        }
        String text = requireText(reason, "取消原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CANCEL", str(companyId), str(id), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.cancel(companyId, current, text, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private List<String> actionsOf(StockFreeze freeze, OperatorContext operator) {
        List<String> actions = new ArrayList<>();
        if (StockFreeze.STATUS_FROZEN.equals(freeze.getStatus())) {
            if (Objects.equals(freeze.getFrozenBy(), operator.getOperatorId())) {
                actions.add(SupplyActions.CANCEL);
            } else {
                actions.add(SupplyActions.RELEASE);
            }
        } else {
            actions.add(SupplyActions.VIEW);
        }
        return actions;
    }

    private StockFreezeVO toVO(StockFreeze freeze, Item item, OperatorContext operator) {
        StockFreezeVO vo = new StockFreezeVO();
        vo.setId(String.valueOf(freeze.getId()));
        vo.setCompanyId(String.valueOf(freeze.getCompanyId()));
        vo.setFreezeNo(freeze.getFreezeNo());
        vo.setItemId(id(freeze.getItemId()));
        if (item != null) {
            vo.setItemCode(item.getItemCode());
            vo.setItemName(item.getItemName());
        }
        vo.setLocationId(id(freeze.getLocationId()));
        vo.setLotNo(freeze.getLotNo());
        vo.setFreezeQty(decimal(freeze.getFreezeQty()));
        vo.setSourceType(freeze.getSourceType());
        vo.setSourceBusinessId(id(freeze.getSourceBusinessId()));
        vo.setFreezeReason(freeze.getFreezeReason());
        vo.setStatus(freeze.getStatus());
        vo.setFrozenBy(id(freeze.getFrozenBy()));
        vo.setFrozenAt(dateTime(freeze.getFrozenAt()));
        vo.setReleasedBy(id(freeze.getReleasedBy()));
        vo.setReleasedAt(dateTime(freeze.getReleasedAt()));
        vo.setReleaseReason(freeze.getReleaseReason());
        vo.setReviewerId(id(freeze.getReviewerId()));
        vo.setReviewedAt(dateTime(freeze.getReviewedAt()));
        vo.setCreatedAt(dateTime(freeze.getCreatedAt()));
        vo.setAvailableActions(actionsOf(freeze, operator));
        return vo;
    }

    private StockFreeze require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少冻结记录ID");
        }
        StockFreeze current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("冻结记录不存在或无权访问");
        }
        return current;
    }

    private Item findItem(Long itemId) {
        if (itemId == null) {
            return null;
        }
        return itemMapper.selectOne(Wrappers.<Item>lambdaQuery()
                .eq(Item::getId, itemId)
                .last("LIMIT 1"));
    }

    private Map<Long, Item> loadItems(List<StockFreeze> records) {
        Map<Long, Item> items = new HashMap<>();
        if (records == null || records.isEmpty()) {
            return items;
        }
        List<Long> ids = records.stream().map(StockFreeze::getItemId).filter(Objects::nonNull)
                .distinct().collect(Collectors.toList());
        if (!ids.isEmpty()) {
            for (Item item : itemMapper.selectBatchIds(ids)) {
                items.put(item.getId(), item);
            }
        }
        return items;
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String normalizeLot(String lotNo) {
        if (lotNo == null || lotNo.trim().isEmpty()) {
            return "";
        }
        String trimmed = lotNo.trim();
        if (trimmed.length() > 64) {
            throw new ServiceException("批次号超长，最多 64 字符");
        }
        return trimmed;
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

    private static String requireText(String value, String label, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException(label + "不能为空");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ServiceException(label + "超长，最多 " + maxLength + " 字符");
        }
        return trimmed;
    }
}
