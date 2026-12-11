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
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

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
        countMapper.insert(count);

        snapshotBalances(count, operator);
        return count.getId();
    }

    /**
     * 按范围快照账面余额生成明细：只取在库量大于 0 的余额行。
     */
    private void snapshotBalances(InventoryCount count, String operator)
    {
        List<InventoryBalance> balances = balanceMapper.selectList(new LambdaQueryWrapper<InventoryBalance>()
                .eq(InventoryBalance::getWarehouseSiteId, count.getWarehouseSiteId())
                .eq(count.getZoneSiteId() != null, InventoryBalance::getZoneSiteId, count.getZoneSiteId())
                .gt(InventoryBalance::getOnHandQty, BigDecimal.ZERO)
                .orderByAsc(InventoryBalance::getMaterialCode)
                .orderByAsc(InventoryBalance::getLocationCode)
                .orderByAsc(InventoryBalance::getLotNo));
        int lineNo = 1;
        for (InventoryBalance balance : balances)
        {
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
