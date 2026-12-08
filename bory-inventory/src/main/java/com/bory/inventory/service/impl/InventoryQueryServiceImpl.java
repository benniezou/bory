package com.bory.inventory.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.InventoryLot;
import com.bory.inventory.domain.InventoryTransaction;
import com.bory.inventory.domain.StockReceipt;
import com.bory.inventory.domain.dto.StockQueryRequest;
import com.bory.inventory.domain.vo.DashboardSummaryVO;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.InventoryLotMapper;
import com.bory.inventory.mapper.InventoryTransactionMapper;
import com.bory.inventory.mapper.StockReceiptMapper;
import com.bory.inventory.service.IInventoryQueryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 库存查询服务实现
 *
 * @author bory
 * @date 2026-11-30
 */
@Service
public class InventoryQueryServiceImpl implements IInventoryQueryService
{
    /** 单据状态：未过账（草稿/待审核/已审核） */
    private static final List<String> STATUS_UNPOSTED = List.of("DRAFT", "PENDING_AUDIT", "AUDITED");

    /** 批次到期预警天数 */
    private static final int LOT_EXPIRY_WARNING_DAYS = 15;

    @Autowired
    private InventoryBalanceMapper balanceMapper;

    @Autowired
    private InventoryLotMapper lotMapper;

    @Autowired
    private InventoryTransactionMapper transactionMapper;

    @Autowired
    private StockReceiptMapper receiptMapper;

    @Override
    public DashboardSummaryVO getDashboardSummary()
    {
        Map<String, Object> metrics = balanceMapper.selectDashboardMetrics();
        DashboardSummaryVO summary = new DashboardSummaryVO();
        summary.setMaterialSkuCount(toLong(metrics.get("skuCount")));
        summary.setTotalOnHandQty(toDecimal(metrics.get("totalOnHandQty")));
        summary.setAvailableQty(toDecimal(metrics.get("availableQty")));
        summary.setIqcPendingQty(toDecimal(metrics.get("iqcPendingQty")));
        summary.setRejectedQty(toDecimal(metrics.get("rejectedQty")));
        summary.setHoldQty(toDecimal(metrics.get("holdQty")));
        summary.setScrapQty(toDecimal(metrics.get("scrapQty")));

        Long pendingReceipts = receiptMapper.selectCount(new LambdaQueryWrapper<StockReceipt>()
                .in(StockReceipt::getDocStatus, STATUS_UNPOSTED));
        Long pendingIqc = balanceMapper.selectCount(new LambdaQueryWrapper<InventoryBalance>()
                .eq(InventoryBalance::getStockStatus, "IQC_PENDING")
                .gt(InventoryBalance::getOnHandQty, BigDecimal.ZERO));
        Long expiryWarnings = lotMapper.selectCount(new LambdaQueryWrapper<InventoryLot>()
                .le(InventoryLot::getExpiryDate, LocalDate.now().plusDays(LOT_EXPIRY_WARNING_DAYS)));

        summary.setPendingReceiptCount(pendingReceipts);
        summary.setPendingIqcCount(pendingIqc);
        summary.setPendingTransferCount(0L);
        summary.setPendingDocCount(pendingReceipts + pendingIqc);
        summary.setWarningCount(expiryWarnings);
        summary.setRecentTransactions(loadRecentTransactions());
        return summary;
    }

    @Override
    public List<Map<String, Object>> getDashboardTodos()
    {
        List<StockReceipt> receipts = receiptMapper.selectList(new LambdaQueryWrapper<StockReceipt>()
                .in(StockReceipt::getDocStatus, STATUS_UNPOSTED)
                .orderByDesc(StockReceipt::getGmtCreate)
                .last("LIMIT 10"));
        List<Map<String, Object>> todos = new ArrayList<>(receipts.size());
        for (StockReceipt receipt : receipts)
        {
            Map<String, Object> row = new HashMap<>();
            row.put("todoType", "RECEIPT");
            row.put("docId", receipt.getId());
            row.put("docNo", receipt.getReceiptNo());
            row.put("title", "入库单[" + receipt.getReceiptNo() + "]待完成过账");
            row.put("status", receipt.getDocStatus());
            row.put("bizDate", receipt.getReceiptDate());
            todos.add(row);
        }
        return todos;
    }

    @Override
    public IPage<InventoryBalance> pageStockBalance(StockQueryRequest request)
    {
        StockQueryRequest q = request == null ? new StockQueryRequest() : request;
        int pageNum = q.getPageNum() != null && q.getPageNum() > 0 ? q.getPageNum() : 1;
        int pageSize = q.getPageSize() != null && q.getPageSize() > 0 ? q.getPageSize() : 20;

        // 名称与编码已冗余在余额行，列表免 join；物料多维按编码/名称模糊
        LambdaQueryWrapper<InventoryBalance> wrapper = new LambdaQueryWrapper<InventoryBalance>()
                .like(StringUtils.hasText(q.getMaterialCode()), InventoryBalance::getMaterialCode, q.getMaterialCode())
                .like(StringUtils.hasText(q.getMaterialName()), InventoryBalance::getMaterialName, q.getMaterialName())
                .eq(q.getWarehouseSiteId() != null, InventoryBalance::getWarehouseSiteId, q.getWarehouseSiteId())
                .eq(q.getZoneSiteId() != null, InventoryBalance::getZoneSiteId, q.getZoneSiteId())
                .eq(q.getLocationSiteId() != null, InventoryBalance::getLocationSiteId, q.getLocationSiteId())
                .like(StringUtils.hasText(q.getLotNo()), InventoryBalance::getLotNo, q.getLotNo())
                .eq(StringUtils.hasText(q.getStockStatus()), InventoryBalance::getStockStatus, q.getStockStatus())
                .in(q.getStockStatusList() != null && !q.getStockStatusList().isEmpty(),
                        InventoryBalance::getStockStatus, q.getStockStatusList())
                .gt(Boolean.TRUE.equals(q.getOnlyInStock()), InventoryBalance::getOnHandQty, BigDecimal.ZERO)
                .orderByAsc(InventoryBalance::getMaterialCode)
                .orderByAsc(InventoryBalance::getWarehouseSiteId)
                .orderByAsc(InventoryBalance::getLocationSiteId);
        return balanceMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public Map<String, Object> getStockDetail(Long balanceId)
    {
        InventoryBalance balance = balanceMapper.selectById(balanceId);
        if (balance == null)
        {
            throw new ServiceException("库存记录不存在");
        }
        InventoryLot lot = balance.getLotId() != null && balance.getLotId() > 0
                ? lotMapper.selectById(balance.getLotId()) : null;
        Map<String, Object> detail = new HashMap<>();
        detail.put("stock", balance);
        detail.put("lot", lot);
        detail.put("transactions", listStockTransactions(balanceId));
        return detail;
    }

    @Override
    public List<InventoryTransaction> listStockTransactions(Long balanceId)
    {
        return transactionMapper.selectList(new LambdaQueryWrapper<InventoryTransaction>()
                .eq(InventoryTransaction::getBalanceId, balanceId)
                .orderByDesc(InventoryTransaction::getTxTime)
                .orderByDesc(InventoryTransaction::getId)
                .last("LIMIT 200"));
    }

    @Override
    public List<InventoryLot> listLotOptions(Long materialId, String lotNo)
    {
        return lotMapper.selectList(new LambdaQueryWrapper<InventoryLot>()
                .eq(materialId != null, InventoryLot::getMaterialId, materialId)
                .like(StringUtils.hasText(lotNo), InventoryLot::getLotNo, lotNo)
                .orderByDesc(InventoryLot::getGmtCreate));
    }

    /** 工作台最近 10 条流水，只取展示所需字段，避免整行下发 */
    private List<Map<String, Object>> loadRecentTransactions()
    {
        List<InventoryTransaction> transactions = transactionMapper.selectList(
                new LambdaQueryWrapper<InventoryTransaction>()
                        .orderByDesc(InventoryTransaction::getTxTime)
                        .orderByDesc(InventoryTransaction::getId)
                        .last("LIMIT 10"));
        List<Map<String, Object>> rows = new ArrayList<>(transactions.size());
        for (InventoryTransaction tx : transactions)
        {
            Map<String, Object> row = new HashMap<>();
            row.put("id", tx.getId());
            row.put("txNo", tx.getTxNo());
            row.put("docNo", tx.getDocNo());
            row.put("bizType", tx.getBizType());
            row.put("materialCode", tx.getMaterialCode());
            row.put("direction", tx.getDirection());
            row.put("changeQty", tx.getChangeQty());
            row.put("afterQty", tx.getAfterQty());
            row.put("txTime", tx.getTxTime());
            rows.add(row);
        }
        return rows;
    }

    private Long toLong(Object value)
    {
        return value == null ? 0L : Long.parseLong(value.toString());
    }

    private BigDecimal toDecimal(Object value)
    {
        return value == null ? BigDecimal.ZERO : new BigDecimal(value.toString());
    }
}
