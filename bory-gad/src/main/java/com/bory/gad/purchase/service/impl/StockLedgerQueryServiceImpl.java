package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.StockBalance;
import com.bory.gad.purchase.domain.StockTransaction;
import com.bory.gad.purchase.dto.StockBalanceQuery;
import com.bory.gad.purchase.dto.StockTransactionQuery;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockTransactionMapper;
import com.bory.gad.purchase.service.StockLedgerQueryService;
import com.bory.gad.purchase.vo.StockBalanceVO;
import com.bory.gad.purchase.vo.StockTransactionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** 余额/流水只读实现：排序字段白名单，物品名称批量补齐，不做任何写操作。 */
@Service
public class StockLedgerQueryServiceImpl implements StockLedgerQueryService {

    private static final int KEYWORD_ITEM_LIMIT = 200;

    private final StockBalanceMapper balanceMapper;

    private final StockTransactionMapper transactionMapper;

    private final ItemMapper itemMapper;

    public StockLedgerQueryServiceImpl(StockBalanceMapper balanceMapper,
                                       StockTransactionMapper transactionMapper,
                                       ItemMapper itemMapper) {
        this.balanceMapper = balanceMapper;
        this.transactionMapper = transactionMapper;
        this.itemMapper = itemMapper;
    }

    @Override
    public IPage<StockBalanceVO> balancePage(StockBalanceQuery query) {
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        List<Long> keywordItemIds = resolveKeywordItemIds(companyId, query.getKeyword());
        if (keywordItemIds != null && keywordItemIds.isEmpty()) {
            return new Page<>(pageNum, pageSize, 0L);
        }
        IPage<StockBalance> source;
        if (query.isAggregateByItem()) {
            source = balanceMapper.selectAggPageByItem(new Page<>(pageNum, pageSize), companyId,
                    query.getItemId(), keywordItemIds, aggOrderBy(query));
        } else {
            var wrapper = Wrappers.<StockBalance>lambdaQuery()
                    .eq(StockBalance::getCompanyId, companyId)
                    .eq(query.getItemId() != null, StockBalance::getItemId, query.getItemId())
                    .eq(query.getLocationId() != null, StockBalance::getLocationId, query.getLocationId())
                    .eq(StringUtils.hasText(query.getLotNo()), StockBalance::getLotNo,
                            query.getLotNo().trim())
                    .in(keywordItemIds != null, StockBalance::getItemId,
                            keywordItemIds == null ? List.of() : keywordItemIds);
            applyBalanceOrder(wrapper, query);
            source = balanceMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        }
        Map<Long, Item> items = loadItems(source.getRecords().stream()
                .map(StockBalance::getItemId).collect(Collectors.toSet()));
        Page<StockBalanceVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream()
                .map(balance -> toBalanceVO(balance, items)).collect(Collectors.toList()));
        return result;
    }

    @Override
    public IPage<StockTransactionVO> transactionPage(StockTransactionQuery query) {
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        var wrapper = Wrappers.<StockTransaction>lambdaQuery()
                .eq(StockTransaction::getCompanyId, companyId)
                .eq(query.getItemId() != null, StockTransaction::getItemId, query.getItemId())
                .eq(query.getLocationId() != null, StockTransaction::getLocationId, query.getLocationId())
                .eq(StringUtils.hasText(query.getLotNo()), StockTransaction::getLotNo, query.getLotNo().trim())
                .eq(StringUtils.hasText(query.getTransactionType()), StockTransaction::getTransactionType,
                        trim(query.getTransactionType()))
                .eq(StringUtils.hasText(query.getDirection()), StockTransaction::getDirection,
                        trim(query.getDirection()))
                .eq(query.getBusinessId() != null, StockTransaction::getBusinessId, query.getBusinessId())
                .eq(StringUtils.hasText(query.getBusinessType()), StockTransaction::getBusinessType,
                        trim(query.getBusinessType()))
                .ge(query.getBeginTime() != null, StockTransaction::getTransactionAt, query.getBeginTime())
                .le(query.getEndTime() != null, StockTransaction::getTransactionAt, query.getEndTime())
                .orderByDesc(StockTransaction::getTransactionAt)
                .orderByDesc(StockTransaction::getId);
        IPage<StockTransaction> source = transactionMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Map<Long, Item> items = loadItems(source.getRecords().stream()
                .map(StockTransaction::getItemId).collect(Collectors.toSet()));
        Page<StockTransactionVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream()
                .map(txn -> toTxnVO(txn, items)).collect(Collectors.toList()));
        return result;
    }

    // ------------------------------------------------------------ 内部

    /** 聚合分页排序白名单：仅三列 + 方向，杜绝拼接用户输入。 */
    private String aggOrderBy(StockBalanceQuery query) {
        boolean asc = "asc".equalsIgnoreCase(query.getSortOrder());
        String field = query.getSortField() == null ? "updated_at" : query.getSortField().trim();
        switch (field) {
            case "available":
            case "availableQty":
                return "available_qty " + (asc ? "ASC" : "DESC");
            case "onHand":
            case "onHandQty":
                return "on_hand_qty " + (asc ? "ASC" : "DESC");
            case "updatedAt":
            default:
                return "updated_at " + (asc ? "ASC" : "DESC");
        }
    }

    private void applyBalanceOrder(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<StockBalance> wrapper,
                                   StockBalanceQuery query) {
        boolean asc = "asc".equalsIgnoreCase(query.getSortOrder());
        String field = query.getSortField() == null ? "updatedAt" : query.getSortField().trim();
        switch (field) {
            case "available":
            case "availableQty":
                wrapper.orderBy(true, asc, StockBalance::getAvailableQty);
                break;
            case "onHand":
            case "onHandQty":
                wrapper.orderBy(true, asc, StockBalance::getOnHandQty);
                break;
            default:
                wrapper.orderBy(true, asc, StockBalance::getUpdatedAt);
                break;
        }
        wrapper.orderByDesc(StockBalance::getId);
    }

    /** @return null = 无关键词过滤；空列表 = 关键词无命中（上层直接返回空页） */
    private List<Long> resolveKeywordItemIds(Long companyId, String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }
        String kw = keyword.trim();
        return itemMapper.selectList(Wrappers.<Item>lambdaQuery()
                        .select(Item::getId)
                        .eq(Item::getCompanyId, companyId)
                        .and(w -> w.like(Item::getItemCode, kw).or().like(Item::getItemName, kw))
                        .last("LIMIT " + KEYWORD_ITEM_LIMIT))
                .stream().map(Item::getId).filter(Objects::nonNull).collect(Collectors.toList());
    }

    private Map<Long, Item> loadItems(Set<Long> itemIds) {
        Set<Long> ids = itemIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return new HashMap<>();
        }
        return itemMapper.selectList(Wrappers.<Item>lambdaQuery()
                        .select(Item::getId, Item::getItemCode, Item::getItemName, Item::getSpecification)
                        .in(Item::getId, ids))
                .stream().collect(Collectors.toMap(Item::getId, item -> item, (a, b) -> a));
    }

    private StockBalanceVO toBalanceVO(StockBalance balance, Map<Long, Item> items) {
        StockBalanceVO vo = new StockBalanceVO();
        vo.setId(balance.getId() == null ? null : String.valueOf(balance.getId()));
        vo.setCompanyId(id(balance.getCompanyId()));
        vo.setItemId(id(balance.getItemId()));
        Item item = items.get(balance.getItemId());
        if (item != null) {
            vo.setItemCode(item.getItemCode());
            vo.setItemName(item.getItemName());
            vo.setSpecification(item.getSpecification());
        }
        vo.setLocationId(id(balance.getLocationId()));
        vo.setLotNo(balance.getLotNo());
        vo.setUnitCode(balance.getUnitCode());
        vo.setOnHandQty(decimal(balance.getOnHandQty()));
        vo.setReservedQty(decimal(balance.getReservedQty()));
        vo.setFrozenQty(decimal(balance.getFrozenQty()));
        vo.setAvailableQty(decimal(balance.getAvailableQty()));
        vo.setAverageUnitCost(decimal(balance.getAverageUnitCost()));
        vo.setInventoryAmount(decimal(balance.getInventoryAmount()));
        vo.setLastTransactionAt(dateTime(balance.getLastTransactionAt()));
        vo.setUpdatedAt(dateTime(balance.getUpdatedAt()));
        return vo;
    }

    private StockTransactionVO toTxnVO(StockTransaction txn, Map<Long, Item> items) {
        StockTransactionVO vo = new StockTransactionVO();
        vo.setId(String.valueOf(txn.getId()));
        vo.setCompanyId(id(txn.getCompanyId()));
        vo.setTransactionNo(txn.getTransactionNo());
        vo.setTransactionType(txn.getTransactionType());
        vo.setBusinessType(txn.getBusinessType());
        vo.setBusinessId(id(txn.getBusinessId()));
        vo.setBusinessLineId(id(txn.getBusinessLineId()));
        vo.setItemId(id(txn.getItemId()));
        Item item = items.get(txn.getItemId());
        if (item != null) {
            vo.setItemCode(item.getItemCode());
            vo.setItemName(item.getItemName());
        }
        vo.setLocationId(id(txn.getLocationId()));
        vo.setLotNo(txn.getLotNo());
        vo.setDirection(txn.getDirection());
        vo.setQuantity(decimal(txn.getQuantity()));
        vo.setUnitCode(txn.getUnitCode());
        vo.setUnitCost(decimal(txn.getUnitCost()));
        vo.setAmount(decimal(txn.getAmount()));
        vo.setBalanceBefore(decimal(txn.getBalanceBefore()));
        vo.setBalanceAfter(decimal(txn.getBalanceAfter()));
        vo.setReversalOfId(id(txn.getReversalOfId()));
        vo.setTransactionAt(dateTime(txn.getTransactionAt()));
        vo.setOperatorId(id(txn.getOperatorId()));
        vo.setCreatedAt(dateTime(txn.getCreatedAt()));
        return vo;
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

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
