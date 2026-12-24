package com.bory.inventory.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryTransaction;
import com.bory.inventory.domain.InventoryTransfer;
import com.bory.inventory.domain.InventoryTransferItem;
import com.bory.inventory.domain.dto.TransferCommand;
import com.bory.inventory.domain.dto.TransferLine;
import com.bory.inventory.mapper.InventoryTransactionMapper;
import com.bory.inventory.mapper.InventoryTransferItemMapper;
import com.bory.inventory.mapper.InventoryTransferMapper;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.inventory.service.IInventoryTransferService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 库存调拨单服务实现
 * <p>
 * 保存只落单据与明细；过账在同一事务内完成调出 OUT 与调入 IN，
 * 调出余额不足整单回滚，调入成本沿用调出移动加权价。
 * 同仓移库时调出/调入仓库相同、库区或库位必须不同。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@Service
public class InventoryTransferServiceImpl implements IInventoryTransferService
{
    /** 编码规则：调拨单 */
    private static final String RULE_CODE = "STOCK_TRANSFER";

    /** 单据类型（台账 doc_type） */
    private static final String DOC_TYPE = "STOCK_TRANSFER";

    /** 调拨类型：跨仓调拨 / 同仓移库 */
    private static final Set<String> ALLOWED_TYPES = Set.of("INTER_WAREHOUSE", "INTRA_WAREHOUSE");

    private static final String STATUS_DRAFT = "DRAFT";

    private static final String STATUS_COMPLETED = "COMPLETED";

    private static final String STATUS_CANCELLED = "CANCELLED";

    private static final String SITE_ENABLED = "ENABLED";

    private static final String MATERIAL_NORMAL = "0";

    private static final String STOCK_AVAILABLE = "AVAILABLE";

    @Autowired
    private InventoryTransferMapper transferMapper;

    @Autowired
    private InventoryTransferItemMapper itemMapper;

    @Autowired
    private InventoryTransactionMapper transactionMapper;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private IInventoryPostingService postingService;

    @Override
    public IPage<InventoryTransfer> selectTransferPage(Page<InventoryTransfer> page, InventoryTransfer query)
    {
        InventoryTransfer q = query == null ? new InventoryTransfer() : query;
        LambdaQueryWrapper<InventoryTransfer> wrapper = new LambdaQueryWrapper<InventoryTransfer>()
                .like(StringUtils.hasText(q.getTransferNo()), InventoryTransfer::getTransferNo, q.getTransferNo())
                .eq(StringUtils.hasText(q.getTransferType()), InventoryTransfer::getTransferType, q.getTransferType())
                .eq(StringUtils.hasText(q.getStatus()), InventoryTransfer::getStatus, q.getStatus())
                .eq(q.getFromWarehouseSiteId() != null, InventoryTransfer::getFromWarehouseSiteId, q.getFromWarehouseSiteId())
                .eq(q.getToWarehouseSiteId() != null, InventoryTransfer::getToWarehouseSiteId, q.getToWarehouseSiteId())
                .orderByDesc(InventoryTransfer::getGmtCreate)
                .orderByDesc(InventoryTransfer::getId);
        return transferMapper.selectPage(page, wrapper);
    }

    @Override
    public InventoryTransfer selectTransferById(Long id)
    {
        InventoryTransfer transfer = transferMapper.selectById(id);
        if (transfer == null)
        {
            throw new ServiceException("调拨单不存在或已删除");
        }
        transfer.setItems(selectItems(id));
        return transfer;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTransfer(InventoryTransfer transfer, String operator)
    {
        validateAndFill(transfer);

        transfer.setId(null);
        transfer.setTransferNo(businessCodeService.generate(RULE_CODE));
        if (transfer.getTransferDate() == null)
        {
            transfer.setTransferDate(LocalDate.now());
        }
        if (!StringUtils.hasText(transfer.getHandlerName()))
        {
            transfer.setHandlerName(operator);
        }
        transfer.setStatus(STATUS_DRAFT);
        transfer.setTotalQty(sumQty(transfer.getItems()));
        transfer.setPostedBy(null);
        transfer.setPostedTime(null);
        transfer.setPostRequestId(null);
        transfer.setCreateBy(operator);
        transfer.setUpdateBy(operator);
        transferMapper.insert(transfer);
        saveItems(transfer.getId(), transfer.getItems(), operator);
        return transfer.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTransfer(InventoryTransfer transfer, String operator)
    {
        if (transfer == null || transfer.getId() == null)
        {
            throw new ServiceException("调拨单ID不能为空");
        }
        InventoryTransfer existing = lockTransfer(transfer.getId());
        if (!STATUS_DRAFT.equals(existing.getStatus()))
        {
            throw new ServiceException("仅草稿状态的调拨单允许编辑");
        }
        validateAndFill(transfer);

        transfer.setTransferNo(existing.getTransferNo());
        transfer.setStatus(STATUS_DRAFT);
        transfer.setTotalQty(sumQty(transfer.getItems()));
        transfer.setCreateBy(null);
        transfer.setUpdateBy(operator);
        transferMapper.updateById(transfer);
        itemMapper.deleteByTransferId(transfer.getId());
        saveItems(transfer.getId(), transfer.getItems(), operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int postTransfer(Long id, String operator)
    {
        InventoryTransfer transfer = lockTransfer(id);
        if (STATUS_COMPLETED.equals(transfer.getStatus()))
        {
            // 幂等重试：已完成直接返回成功，不重复调拨
            return 0;
        }
        if (!STATUS_DRAFT.equals(transfer.getStatus()))
        {
            throw new ServiceException("仅草稿状态的调拨单允许过账，当前状态：" + transfer.getStatus());
        }
        List<InventoryTransferItem> items = selectItems(id);
        if (items.isEmpty())
        {
            throw new ServiceException("调拨明细不能为空");
        }

        int written = postingService.postTransfer(buildCommand(transfer, items, operator));
        backfillUnitCost(id, items);

        InventoryTransfer update = new InventoryTransfer();
        update.setId(id);
        update.setStatus(STATUS_COMPLETED);
        update.setTotalQty(sumQty(items));
        update.setPostedBy(operator);
        update.setPostedTime(LocalDateTime.now());
        update.setPostRequestId("POST-" + id);
        update.setUpdateBy(operator);
        transferMapper.updateById(update);
        return written;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cancelTransfer(Long id, String operator)
    {
        InventoryTransfer transfer = lockTransfer(id);
        if (STATUS_COMPLETED.equals(transfer.getStatus()))
        {
            throw new ServiceException("已完成调拨单不允许作废，如需回退请创建反向调拨单");
        }
        if (STATUS_CANCELLED.equals(transfer.getStatus()))
        {
            return 0;
        }
        InventoryTransfer update = new InventoryTransfer();
        update.setId(id);
        update.setStatus(STATUS_CANCELLED);
        update.setUpdateBy(operator);
        transferMapper.updateById(update);
        return 1;
    }

    /**
     * 主档 + 明细校验；同时把物料快照、批次规则、库存状态写回明细。
     */
    private void validateAndFill(InventoryTransfer transfer)
    {
        if (transfer == null)
        {
            throw new ServiceException("调拨单不能为空");
        }
        if (!ALLOWED_TYPES.contains(transfer.getTransferType()))
        {
            throw new ServiceException("调拨类型只支持跨仓调拨/同仓移库");
        }
        Site fromWarehouse = requireSite(transfer.getFromWarehouseSiteId(), "调出仓库");
        Site toWarehouse = requireSite(transfer.getToWarehouseSiteId(), "调入仓库");
        if ("INTRA_WAREHOUSE".equals(transfer.getTransferType())
                && !fromWarehouse.getId().equals(toWarehouse.getId()))
        {
            throw new ServiceException("同仓移库的调出仓库与调入仓库必须相同");
        }
        if ("INTER_WAREHOUSE".equals(transfer.getTransferType())
                && fromWarehouse.getId().equals(toWarehouse.getId()))
        {
            throw new ServiceException("跨仓调拨的调出仓库与调入仓库不能相同，同仓请选择同仓移库");
        }
        transfer.setFromWarehouseName(fromWarehouse.getSiteName());
        transfer.setToWarehouseName(toWarehouse.getSiteName());

        List<InventoryTransferItem> items = transfer.getItems();
        if (items == null || items.isEmpty())
        {
            throw new ServiceException("调拨明细不能为空");
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(
                items.stream().map(InventoryTransferItem::getMaterialId).filter(Objects::nonNull).toList());
        Map<Long, String> unitNames = materialInfoFiller.loadUnitNames(
                materials.values().stream().map(Material::getBaseUnitId).filter(Objects::nonNull).distinct().toList());
        Map<Long, Site> siteCache = new HashMap<>();

        int index = 1;
        for (InventoryTransferItem item : items)
        {
            if (item == null)
            {
                throw new ServiceException(String.format("第 %d 行明细为空", index));
            }
            Material material = item.getMaterialId() == null ? null : materials.get(item.getMaterialId());
            if (material == null)
            {
                throw new ServiceException(String.format("第 %d 行物料不存在或已删除", index));
            }
            if (!MATERIAL_NORMAL.equals(material.getStatus()))
            {
                throw new ServiceException(String.format("第 %d 行物料【%s】已停用或淘汰，不允许调拨",
                        index, material.getMaterialCode()));
            }
            item.setMaterialCode(material.getMaterialCode());
            item.setMaterialName(material.getMaterialName());
            item.setSpecModel(material.getSpecModel());
            item.setBaseUnitId(material.getBaseUnitId());
            String baseUom = material.getBaseUnitId() == null ? null : unitNames.get(material.getBaseUnitId());
            if (!StringUtils.hasText(baseUom))
            {
                baseUom = item.getBaseUom();
            }
            if (!StringUtils.hasText(baseUom))
            {
                throw new ServiceException(String.format("第 %d 行基本单位缺失，请先维护物料的计量单位", index));
            }
            item.setBaseUom(baseUom);

            if (item.getTransferQty() == null || item.getTransferQty().signum() <= 0)
            {
                throw new ServiceException(String.format("第 %d 行调拨数量必须大于 0", index));
            }
            item.setTransferQty(item.getTransferQty().setScale(6, RoundingMode.HALF_UP));
            if ("1".equals(material.getIsBatch()))
            {
                if (!StringUtils.hasText(item.getLotNo()))
                {
                    throw new ServiceException(String.format("第 %d 行物料启用批次管理，必须填写批次号", index));
                }
                item.setLotNo(item.getLotNo().trim());
            }
            else
            {
                item.setLotNo("");
            }
            item.setStockStatus(StringUtils.hasText(item.getStockStatus())
                    ? item.getStockStatus().trim() : STOCK_AVAILABLE);
            if (!STOCK_AVAILABLE.equals(item.getStockStatus()))
            {
                throw new ServiceException(String.format("第 %d 行库存状态【%s】不允许调拨，仅可用(AVAILABLE)状态可调拨",
                        index, item.getStockStatus()));
            }

            if (item.getFromZoneSiteId() == null)
            {
                throw new ServiceException(String.format("第 %d 行调出库区不能为空", index));
            }
            Site fromZone = requireSite(siteCache, item.getFromZoneSiteId(), "调出库区");
            if (!isUnder(fromZone, fromWarehouse))
            {
                throw new ServiceException(String.format("第 %d 行调出库区【%s】不属于调出仓库",
                        index, fromZone.getSiteName()));
            }
            if (item.getFromLocationSiteId() == null)
            {
                throw new ServiceException(String.format("第 %d 行调出库位不能为空", index));
            }
            Site fromLocation = requireSite(siteCache, item.getFromLocationSiteId(), "调出库位");
            if (!isUnder(fromLocation, fromZone))
            {
                throw new ServiceException(String.format("第 %d 行调出库位【%s】不属于调出库区",
                        index, fromLocation.getSiteName()));
            }
            if (item.getToZoneSiteId() == null)
            {
                throw new ServiceException(String.format("第 %d 行调入库区不能为空", index));
            }
            Site toZone = requireSite(siteCache, item.getToZoneSiteId(), "调入库区");
            if (!isUnder(toZone, toWarehouse))
            {
                throw new ServiceException(String.format("第 %d 行调入库区【%s】不属于调入仓库",
                        index, toZone.getSiteName()));
            }
            if (item.getToLocationSiteId() == null)
            {
                throw new ServiceException(String.format("第 %d 行调入库位不能为空", index));
            }
            Site toLocation = requireSite(siteCache, item.getToLocationSiteId(), "调入库位");
            if (!isUnder(toLocation, toZone))
            {
                throw new ServiceException(String.format("第 %d 行调入库位【%s】不属于调入库区",
                        index, toLocation.getSiteName()));
            }
            if (fromLocation.getId().equals(toLocation.getId()))
            {
                throw new ServiceException(String.format("第 %d 行调出与调入库位不能相同", index));
            }

            item.setLineNo(index);
            item.setUnitCost(BigDecimal.ZERO.setScale(6));
            index++;
        }
    }

    private void saveItems(Long transferId, List<InventoryTransferItem> items, String operator)
    {
        int lineNo = 1;
        for (InventoryTransferItem item : items)
        {
            item.setId(null);
            item.setTransferId(transferId);
            item.setLineNo(lineNo++);
            item.setCreateBy(operator);
            item.setUpdateBy(operator);
            itemMapper.insert(item);
        }
    }

    private List<InventoryTransferItem> selectItems(Long transferId)
    {
        return itemMapper.selectList(new LambdaQueryWrapper<InventoryTransferItem>()
                .eq(InventoryTransferItem::getTransferId, transferId)
                .orderByAsc(InventoryTransferItem::getLineNo));
    }

    private TransferCommand buildCommand(InventoryTransfer transfer, List<InventoryTransferItem> items, String operator)
    {
        TransferCommand command = new TransferCommand();
        command.setDocId(transfer.getId());
        command.setDocNo(transfer.getTransferNo());
        command.setBizType("TRANSFER");
        command.setFromWarehouseSiteId(transfer.getFromWarehouseSiteId());
        command.setToWarehouseSiteId(transfer.getToWarehouseSiteId());
        command.setBizDate(transfer.getTransferDate());
        command.setOperator(operator);
        for (InventoryTransferItem item : items)
        {
            TransferLine line = new TransferLine();
            line.setLineNo(item.getLineNo());
            line.setDocLineId(item.getId());
            line.setMaterialId(item.getMaterialId());
            line.setMaterialCode(item.getMaterialCode());
            line.setMaterialName(item.getMaterialName());
            line.setSpecModel(item.getSpecModel());
            line.setBaseUnitId(item.getBaseUnitId());
            line.setBaseUom(item.getBaseUom());
            line.setQty(item.getTransferQty());
            line.setFromZoneSiteId(item.getFromZoneSiteId());
            line.setFromLocationSiteId(item.getFromLocationSiteId());
            line.setToZoneSiteId(item.getToZoneSiteId());
            line.setToLocationSiteId(item.getToLocationSiteId());
            line.setLotNo(item.getLotNo());
            line.setStockStatus(item.getStockStatus());
            command.getLines().add(line);
        }
        return command;
    }

    /**
     * 过账后把调出流水记账单价回填到明细行，作为成本快照。
     */
    private void backfillUnitCost(Long transferId, List<InventoryTransferItem> items)
    {
        List<InventoryTransaction> txs = transactionMapper.selectList(
                new LambdaQueryWrapper<InventoryTransaction>()
                        .eq(InventoryTransaction::getDocType, DOC_TYPE)
                        .eq(InventoryTransaction::getDocId, transferId)
                        .eq(InventoryTransaction::getDirection, "OUT"));
        for (InventoryTransferItem item : items)
        {
            for (InventoryTransaction tx : txs)
            {
                if (tx.getDocLineId() != null && tx.getDocLineId().equals(item.getId()))
                {
                    InventoryTransferItem update = new InventoryTransferItem();
                    update.setId(item.getId());
                    update.setUnitCost(tx.getUnitCost());
                    itemMapper.updateById(update);
                    break;
                }
            }
        }
    }

    private BigDecimal sumQty(List<InventoryTransferItem> items)
    {
        BigDecimal total = BigDecimal.ZERO.setScale(6);
        for (InventoryTransferItem item : items)
        {
            if (item.getTransferQty() != null)
            {
                total = total.add(item.getTransferQty());
            }
        }
        return total;
    }

    private InventoryTransfer lockTransfer(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("调拨单ID不能为空");
        }
        InventoryTransfer transfer = transferMapper.selectByIdForUpdate(id);
        if (transfer == null)
        {
            throw new ServiceException("调拨单不存在或已删除");
        }
        return transfer;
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

    private Site requireSite(Map<Long, Site> cache, Long siteId, String label)
    {
        Site site = cache.get(siteId);
        if (site == null)
        {
            site = requireSite(siteId, label);
            cache.put(siteId, site);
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
