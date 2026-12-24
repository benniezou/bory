package com.bory.inventory.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.InventoryCount;
import com.bory.inventory.domain.InventoryCountItem;
import com.bory.inventory.domain.dto.CountAdjustCommand;
import com.bory.inventory.domain.dto.CountAdjustLine;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.InventoryCountItemMapper;
import com.bory.inventory.mapper.InventoryCountMapper;
import com.bory.inventory.service.IInventoryCountService;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * 库存盘点单服务实现
 * <p>
 * 创建时按范围快照 inv_balance（book_qty = 当时在库量，unit_cost 同步快照）；
 * 实盘录入只更新 actual_qty 与盘点人，差异由数据库生成列 diff_qty 计算；
 * 过账把实盘行翻译成 CountAdjustCommand，由台账服务写盘盈/盘亏流水。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@Service
public class InventoryCountServiceImpl implements IInventoryCountService
{
    private static final Logger log = LoggerFactory.getLogger(InventoryCountServiceImpl.class);

    /** 编码规则：盘点单 */
    private static final String RULE_CODE = "STOCK_COUNT";

    /** 单据类型（台账 doc_type） */
    private static final String DOC_TYPE = "STOCK_COUNT";

    /** 盘点范围：整仓 / 按库区 */
    private static final Set<String> ALLOWED_SCOPES = Set.of("WAREHOUSE", "ZONE");

    private static final String STATUS_DRAFT = "DRAFT";

    private static final String STATUS_POSTED = "POSTED";

    private static final String STATUS_CANCELLED = "CANCELLED";

    private static final String SITE_ENABLED = "ENABLED";

    /**
     * 库存状态：合格可用。盘点快照的可盘状态与过账端盘亏核销白名单同源
     * （InventoryPostingServiceImpl.postCountAdjust 调 assertDisposalAllowed(Set.of("AVAILABLE"))），
     * 非该状态行纳入快照只会生成"录了也过不了账"的明细，故排除并留痕，不静默丢行。
     */
    private static final String STOCK_STATUS_AVAILABLE = "AVAILABLE";

    /** 列宽守卫：inv_count.remark 为 varchar(500)，库端开启 STRICT_TRANS_TABLES，超长直接报错 */
    private static final int REMARK_MAX_LENGTH = 500;

    /** 用户备注与系统提示的分隔符 */
    private static final String REMARK_HINT_SEPARATOR = " | ";

    @Autowired
    private InventoryCountMapper countMapper;

    @Autowired
    private InventoryCountItemMapper itemMapper;

    @Autowired
    private InventoryBalanceMapper balanceMapper;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private IInventoryPostingService postingService;

    @Override
    public IPage<InventoryCount> selectCountPage(Page<InventoryCount> page, InventoryCount query)
    {
        InventoryCount q = query == null ? new InventoryCount() : query;
        LambdaQueryWrapper<InventoryCount> wrapper = new LambdaQueryWrapper<InventoryCount>()
                .like(StringUtils.hasText(q.getCountNo()), InventoryCount::getCountNo, q.getCountNo())
                .eq(StringUtils.hasText(q.getStatus()), InventoryCount::getStatus, q.getStatus())
                .eq(StringUtils.hasText(q.getCountScope()), InventoryCount::getCountScope, q.getCountScope())
                .eq(q.getWarehouseSiteId() != null, InventoryCount::getWarehouseSiteId, q.getWarehouseSiteId())
                .orderByDesc(InventoryCount::getGmtCreate)
                .orderByDesc(InventoryCount::getId);
        return countMapper.selectPage(page, wrapper);
    }

    @Override
    public InventoryCount selectCountById(Long id)
    {
        InventoryCount count = countMapper.selectById(id);
        if (count == null)
        {
            throw new ServiceException("盘点单不存在或已删除");
        }
        count.setItems(selectItems(id));
        return count;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createCount(InventoryCount count, String operator)
    {
        if (count == null)
        {
            throw new ServiceException("盘点单不能为空");
        }
        if (!ALLOWED_SCOPES.contains(count.getCountScope()))
        {
            throw new ServiceException("盘点范围只支持整仓盘点/按库区盘点");
        }
        Site warehouse = requireSite(count.getWarehouseSiteId(), "盘点仓库");
        count.setWarehouseName(warehouse.getSiteName());
        Site zone = null;
        if ("ZONE".equals(count.getCountScope()))
        {
            if (count.getZoneSiteId() == null)
            {
                throw new ServiceException("按库区盘点时库区不能为空");
            }
            zone = requireSite(count.getZoneSiteId(), "盘点库区");
            if (!isUnder(zone, warehouse))
            {
                throw new ServiceException("库区【" + zone.getSiteName() + "】不属于所选盘点仓库");
            }
            count.setZoneName(zone.getSiteName());
        }
        else
        {
            count.setZoneSiteId(null);
            count.setZoneName(null);
        }

        count.setId(null);
        count.setCountNo(businessCodeService.generate(RULE_CODE));
        if (count.getCountDate() == null)
        {
            count.setCountDate(LocalDate.now());
        }
        count.setIsBlind(Integer.valueOf(1).equals(count.getIsBlind()) ? 1 : 0);
        count.setStatus(STATUS_DRAFT);
        count.setTotalGainQty(BigDecimal.ZERO.setScale(6));
        count.setTotalLossQty(BigDecimal.ZERO.setScale(6));
        count.setPostedBy(null);
        count.setPostedTime(null);
        count.setPostRequestId(null);
        count.setCreateBy(operator);
        count.setUpdateBy(operator);
        List<InventoryBalance> balances = queryScopeBalances(count);
        appendExcludedHint(count, balances);
        countMapper.insert(count);

        snapshotBalances(count, operator, balances);
        return count.getId();
    }

    /**
     * 按范围（仓库/库区）取快照范围内全部余额行：不再按在库量过滤，
     * 零库存与（逻辑上可能存在的）负库存行必须进入结果以便暴露与录入。
     */
    private List<InventoryBalance> queryScopeBalances(InventoryCount count)
    {
        return balanceMapper.selectList(new LambdaQueryWrapper<InventoryBalance>()
                .eq(InventoryBalance::getWarehouseSiteId, count.getWarehouseSiteId())
                .eq(count.getZoneSiteId() != null, InventoryBalance::getZoneSiteId, count.getZoneSiteId())
                .orderByAsc(InventoryBalance::getMaterialCode)
                .orderByAsc(InventoryBalance::getLocationCode)
                .orderByAsc(InventoryBalance::getLotNo));
    }

    /**
     * 非可盘状态行不静默丢行：log.warn 汇总（按状态分列），并把可读提示追加到
     * 盘点单 remark（既有列，不新增 DDL/DML），供创建后在单据上直接看到口径差异。
     * <p>
     * remark 列宽 varchar(500) 且库端开启 STRICT_TRANS_TABLES，因此提示只在剩余空间内落盘：
     * 用户原文优先，放不下时截断提示，空间耗尽则仅保留 log.warn，
     * 避免把"口径提示"变成盘点单创建失败。
     */
    private void appendExcludedHint(InventoryCount count, List<InventoryBalance> balances)
    {
        Map<String, Integer> excludedByStatus = countExcludedByStatus(balances);
        if (excludedByStatus.isEmpty())
        {
            return;
        }
        int total = excludedByStatus.values().stream().mapToInt(Integer::intValue).sum();
        String detail = excludedByStatus.entrySet().stream()
                .map(e -> e.getKey() + " " + e.getValue() + " 行")
                .collect(Collectors.joining("、"));
        log.warn("盘点范围[仓库={}, 库区={}]内 {} 行非可用状态库存（{}）未纳入本次盘点快照",
                count.getWarehouseSiteId(), count.getZoneSiteId(), total, detail);
        String original = count.getRemark();
        String prefix = StringUtils.hasText(original) ? original + REMARK_HINT_SEPARATOR : "";
        int room = REMARK_MAX_LENGTH - prefix.length();
        if (room <= 0)
        {
            return;
        }
        String tip = "系统提示：本范围内 " + total + " 行非可用状态库存（" + detail
                + "）按过账口径不参与盘点，请经处置单据消化";
        if (tip.length() > room)
        {
            tip = tip.substring(0, room);
        }
        count.setRemark(prefix + tip);
    }

    /**
     * 按范围快照账面余额生成明细：纳入全部在库量（含 0 与负数）的可盘状态余额行；
     * 非可盘状态行已在 appendExcludedHint 中留痕，不生成明细。
     */
    private void snapshotBalances(InventoryCount count, String operator, List<InventoryBalance> balances)
    {
        int lineNo = 1;
        for (InventoryBalance balance : balances)
        {
            if (!STOCK_STATUS_AVAILABLE.equals(balance.getStockStatus()))
            {
                continue;
            }
            InventoryCountItem item = new InventoryCountItem();
            item.setCountId(count.getId());
            item.setLineNo(lineNo++);
            item.setBalanceId(balance.getId());
            item.setMaterialId(balance.getMaterialId());
            item.setMaterialCode(balance.getMaterialCode());
            item.setMaterialName(balance.getMaterialName());
            item.setSpecModel(balance.getSpecModel());
            item.setBaseUnitId(balance.getBaseUnitId());
            item.setBaseUom(balance.getBaseUom());
            item.setWarehouseSiteId(balance.getWarehouseSiteId());
            item.setZoneSiteId(balance.getZoneSiteId());
            item.setLocationSiteId(balance.getLocationSiteId());
            item.setLocationCode(balance.getLocationCode());
            item.setLotNo(balance.getLotNo());
            item.setStockStatus(balance.getStockStatus());
            item.setBookQty(balance.getOnHandQty());
            item.setActualQty(null);
            item.setUnitCost(balance.getUnitCost());
            item.setCreateBy(operator);
            item.setUpdateBy(operator);
            itemMapper.insert(item);
        }
    }

    /** 统计范围内非可盘状态余额行的数量分布（按状态分列，空状态以"未标记"归组）。 */
    private Map<String, Integer> countExcludedByStatus(List<InventoryBalance> balances)
    {
        Map<String, Integer> excludedByStatus = new TreeMap<>();
        for (InventoryBalance balance : balances)
        {
            String status = balance.getStockStatus();
            if (!STOCK_STATUS_AVAILABLE.equals(status))
            {
                excludedByStatus.merge(StringUtils.hasText(status) ? status : "未标记", 1, Integer::sum);
            }
        }
        return excludedByStatus;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCount(InventoryCount count, String operator)
    {
        if (count == null || count.getId() == null)
        {
            throw new ServiceException("盘点单ID不能为空");
        }
        InventoryCount existing = lockCount(count.getId());
        if (!STATUS_DRAFT.equals(existing.getStatus()))
        {
            throw new ServiceException("仅草稿状态的盘点单允许录入实盘");
        }
        if (count.getItems() == null || count.getItems().isEmpty())
        {
            throw new ServiceException("盘点明细不能为空");
        }
        for (InventoryCountItem input : count.getItems())
        {
            if (input == null || input.getId() == null)
            {
                continue;
            }
            if (input.getActualQty() != null && input.getActualQty().signum() < 0)
            {
                throw new ServiceException("实盘数量不能为负数");
            }
            InventoryCountItem stored = itemMapper.selectById(input.getId());
            if (stored == null || !existing.getId().equals(stored.getCountId()))
            {
                throw new ServiceException("盘点明细与盘点单不匹配，请刷新后重试");
            }
            InventoryCountItem update = new InventoryCountItem();
            update.setId(input.getId());
            update.setActualQty(input.getActualQty());
            update.setCounterName(input.getCounterName());
            update.setUpdateBy(operator);
            itemMapper.updateById(update);
        }
        InventoryCount totals = computeTotals(selectItems(count.getId()));
        InventoryCount update = new InventoryCount();
        update.setId(count.getId());
        update.setTotalGainQty(totals.getTotalGainQty());
        update.setTotalLossQty(totals.getTotalLossQty());
        update.setUpdateBy(operator);
        countMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int postCount(Long id, String operator)
    {
        InventoryCount count = lockCount(id);
        if (STATUS_POSTED.equals(count.getStatus()))
        {
            // 幂等重试：已过账直接返回成功，不重复调账
            return 0;
        }
        if (!STATUS_DRAFT.equals(count.getStatus()))
        {
            throw new ServiceException("仅草稿状态的盘点单允许过账，当前状态：" + count.getStatus());
        }
        List<InventoryCountItem> items = selectItems(id);
        boolean hasActual = items.stream().anyMatch(item -> item.getActualQty() != null);
        if (!hasActual)
        {
            throw new ServiceException("尚无实盘录入，不能过账");
        }

        int written = postingService.postCountAdjust(buildCommand(count, items, operator));

        InventoryCount totals = computeTotals(items);
        InventoryCount update = new InventoryCount();
        update.setId(id);
        update.setStatus(STATUS_POSTED);
        update.setTotalGainQty(totals.getTotalGainQty());
        update.setTotalLossQty(totals.getTotalLossQty());
        update.setPostedBy(operator);
        update.setPostedTime(LocalDateTime.now());
        update.setPostRequestId("POST-" + id);
        update.setUpdateBy(operator);
        countMapper.updateById(update);
        return written;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cancelCount(Long id, String operator)
    {
        InventoryCount count = lockCount(id);
        if (STATUS_POSTED.equals(count.getStatus()))
        {
            throw new ServiceException("已过账盘点单不允许作废");
        }
        if (STATUS_CANCELLED.equals(count.getStatus()))
        {
            return 0;
        }
        InventoryCount update = new InventoryCount();
        update.setId(id);
        update.setStatus(STATUS_CANCELLED);
        update.setUpdateBy(operator);
        countMapper.updateById(update);
        return 1;
    }

    private CountAdjustCommand buildCommand(InventoryCount count, List<InventoryCountItem> items, String operator)
    {
        CountAdjustCommand command = new CountAdjustCommand();
        command.setDocId(count.getId());
        command.setDocNo(count.getCountNo());
        command.setBizType("STOCKTAKE");
        command.setWarehouseSiteId(count.getWarehouseSiteId());
        command.setBizDate(count.getCountDate());
        command.setOperator(operator);
        for (InventoryCountItem item : items)
        {
            if (item.getActualQty() == null)
            {
                continue;
            }
            CountAdjustLine line = new CountAdjustLine();
            line.setLineNo(item.getLineNo());
            line.setDocLineId(item.getId());
            line.setBalanceId(item.getBalanceId());
            line.setMaterialId(item.getMaterialId());
            line.setMaterialCode(item.getMaterialCode());
            line.setMaterialName(item.getMaterialName());
            line.setBaseUom(item.getBaseUom());
            line.setBookQty(item.getBookQty());
            line.setActualQty(item.getActualQty());
            line.setUnitCost(item.getUnitCost());
            command.getLines().add(line);
        }
        return command;
    }

    /**
     * 盈亏合计：只统计已录入实盘的明细行，正差计入盘盈、负差计入盘亏。
     */
    private InventoryCount computeTotals(List<InventoryCountItem> items)
    {
        BigDecimal gain = BigDecimal.ZERO.setScale(6);
        BigDecimal loss = BigDecimal.ZERO.setScale(6);
        for (InventoryCountItem item : items)
        {
            if (item.getActualQty() == null)
            {
                continue;
            }
            BigDecimal book = item.getBookQty() == null ? BigDecimal.ZERO : item.getBookQty();
            BigDecimal diff = item.getActualQty().subtract(book);
            if (diff.signum() > 0)
            {
                gain = gain.add(diff);
            }
            else if (diff.signum() < 0)
            {
                loss = loss.add(diff.abs());
            }
        }
        InventoryCount totals = new InventoryCount();
        totals.setTotalGainQty(gain);
        totals.setTotalLossQty(loss);
        return totals;
    }

    private List<InventoryCountItem> selectItems(Long countId)
    {
        return itemMapper.selectList(new LambdaQueryWrapper<InventoryCountItem>()
                .eq(InventoryCountItem::getCountId, countId)
                .orderByAsc(InventoryCountItem::getLineNo));
    }

    private InventoryCount lockCount(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("盘点单ID不能为空");
        }
        InventoryCount count = countMapper.selectByIdForUpdate(id);
        if (count == null)
        {
            throw new ServiceException("盘点单不存在或已删除");
        }
        return count;
    }

    private Site requireSite(Long siteId, String label)
    {
        Site site = siteId == null ? null : siteMapper.selectById(siteId);
        if (site == null)
        {
            throw new ServiceException(label + "不存在或已删除");
        }
        if (!SITE_ENABLED.equals(site.getStatus()))
        {
            throw new ServiceException(label + "【" + site.getSiteName() + "】已停用");
        }
        return site;
    }

    private boolean isUnder(Site child, Site parent)
    {
        String parentPath = parent.getNodePath();
        String childPath = child.getNodePath();
        return parentPath != null && childPath != null && childPath.startsWith(parentPath);
    }
}
