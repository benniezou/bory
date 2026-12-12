package com.bory.purchase.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.asset.domain.dto.AssetCapitalizationSourceCommand;
import com.bory.asset.service.IAssetCapitalizationService;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.inventory.domain.dto.InboundCommand;
import com.bory.inventory.domain.dto.InboundLine;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.domain.PurchaseReceipt;
import com.bory.purchase.domain.PurchaseReceiptItem;
import com.bory.purchase.mapper.PurchaseOrderItemMapper;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import com.bory.purchase.mapper.PurchaseReceiptItemMapper;
import com.bory.purchase.mapper.PurchaseReceiptMapper;
import com.bory.purchase.service.IPurchaseOrderService;
import com.bory.purchase.service.IPurchaseReceiptService;
import com.bory.purchase.service.support.PurchaseInfoFiller;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.supplier.domain.Supplier;
import com.bory.system.service.IBusinessCodeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 采购收货 Service 实现
 * <p>
 * 收货确认是唯一改写订单累计数量与执行状态的入口，落单、回写订单行、刷新订单状态
 * 在同一事务内完成；合格数量同时交给库存台账服务写入 inv_balance/inv_transaction，
 * 命中检验基线的行入 IQC_PENDING 并同步建检验批。合格数量大于 0 的行必须指定入库仓库与库位，
 * 缺失时整单拒绝（不再静默跳过台账），保证「收货已入库」与「库存有流水」始终同源。
 * 资产类合格行另同事务写入待转固池，入池失败整单回滚。作废先取消未完成检验批，
 * 再按原路扣回（含合格数量）；已转固的收货单拒绝作废，订单已关闭时也拒绝。
 * 数量校验四道：行内恒等式「合格 + 不合格 + 拒收 = 本次到货」、本次到货不超过剩余可收量、
 * 四类数量均不得为负、合格行仓储信息必填。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class PurchaseReceiptServiceImpl implements IPurchaseReceiptService
{
    private static final Logger log = LoggerFactory.getLogger(PurchaseReceiptServiceImpl.class);

    /** 编码规则：采购收货单 */
    private static final String RULE_GR = "PURCHASE_RECEIPT";

    /** 订单审批状态：已生效 */
    private static final String AUDIT_APPROVED = "2";

    /** 订单执行状态：已关闭 */
    private static final String PO_CLOSED = "3";

    /** 订单行状态：待到货 / 部分到货 / 已完成 */
    private static final String LINE_WAITING = "0";

    private static final String LINE_PARTIAL = "1";

    private static final String LINE_DONE = "2";

    /** 收货单状态：已入库 / 已作废 */
    private static final String RECEIPT_STORED = "2";

    private static final String RECEIPT_CANCELLED = "3";

    /** 地点状态：启用 */
    private static final String SITE_ENABLED = "ENABLED";

    @Autowired
    private PurchaseReceiptMapper purchaseReceiptMapper;

    @Autowired
    private PurchaseReceiptItemMapper purchaseReceiptItemMapper;

    @Autowired
    private PurchaseOrderMapper purchaseOrderMapper;

    @Autowired
    private PurchaseOrderItemMapper purchaseOrderItemMapper;

    @Autowired
    private IPurchaseOrderService purchaseOrderService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private PurchaseInfoFiller infoFiller;

    @Autowired
    private IInventoryPostingService inventoryPostingService;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private IAssetCapitalizationService assetCapitalizationService;

    @Override
    public List<PurchaseReceipt> selectReceiptList(PurchaseReceipt query)
    {
        return purchaseReceiptMapper.selectList(buildQuery(query));
    }

    @Override
    public IPage<PurchaseReceipt> selectReceiptPage(Page<PurchaseReceipt> page, PurchaseReceipt query)
    {
        IPage<PurchaseReceipt> result = purchaseReceiptMapper.selectPage(page, buildQuery(query));
        infoFiller.fillReceipts(result.getRecords());
        fillPoNos(result.getRecords());
        return result;
    }

    /** 列表条件只此一份：分页与不分页必须同源 */
    private LambdaQueryWrapper<PurchaseReceipt> buildQuery(PurchaseReceipt query)
    {
        PurchaseReceipt q = query == null ? new PurchaseReceipt() : query;
        return new LambdaQueryWrapper<PurchaseReceipt>()
                .like(StringUtils.isNotEmpty(q.getReceiptNo()), PurchaseReceipt::getReceiptNo, q.getReceiptNo())
                .eq(q.getPoId() != null, PurchaseReceipt::getPoId, q.getPoId())
                .eq(q.getSupplierId() != null, PurchaseReceipt::getSupplierId, q.getSupplierId())
                .eq(StringUtils.isNotEmpty(q.getReceiptStatus()), PurchaseReceipt::getReceiptStatus, q.getReceiptStatus())
                .orderByDesc(PurchaseReceipt::getGmtCreate)
                .orderByDesc(PurchaseReceipt::getId);
    }

    @Override
    public PurchaseReceipt selectReceiptById(Long id)
    {
        PurchaseReceipt receipt = purchaseReceiptMapper.selectById(id);
        if (receipt == null)
        {
            throw new ServiceException("采购收货单不存在或已删除");
        }
        List<PurchaseReceiptItem> items = selectItems(id);
        infoFiller.fillReceiptItems(items);
        receipt.setItems(items);
        infoFiller.fillReceipt(receipt);
        if (receipt.getPoId() != null)
        {
            PurchaseOrder order = purchaseOrderMapper.selectById(receipt.getPoId());
            if (order != null)
            {
                receipt.setPoNo(order.getPoNo());
                // 资产标识来自订单行：收货明细表不落这两列，只在详情回填供前端只读展示
                Map<Long, PurchaseOrderItem> orderItems = loadOrderItems(receipt.getPoId());
                for (PurchaseReceiptItem item : items)
                {
                    PurchaseOrderItem orderItem = orderItems.get(item.getPoItemId());
                    if (orderItem != null)
                    {
                        item.setAssetFlag(orderItem.getAssetFlag());
                        item.setAssetCategory(orderItem.getAssetCategory());
                    }
                }
            }
        }
        return receipt;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createReceipt(PurchaseReceipt receipt)
    {
        if (receipt == null || receipt.getPoId() == null)
        {
            throw new ServiceException("关联采购订单不能为空");
        }
        List<PurchaseReceiptItem> items = receipt.getItems();
        if (items == null || items.isEmpty())
        {
            throw new ServiceException("收货明细不能为空");
        }
        // 锁订单头再校验与回写：同一订单的收货/作废/审批/关闭串行，
        // 并发收货不会各自读到旧累计数量后互相覆盖
        PurchaseOrder order = purchaseOrderMapper.selectByIdForUpdate(receipt.getPoId());
        if (order == null)
        {
            throw new ServiceException("采购订单不存在或已删除");
        }
        // 请求号判重放在订单行锁之后：同一订单的重试请求串行化，超时重试返回首次生成的收货单
        String requestId = receipt.getRequestId() == null ? null : receipt.getRequestId().trim();
        if (StringUtils.isNotEmpty(requestId))
        {
            PurchaseReceipt existing = purchaseReceiptMapper.selectOne(new LambdaQueryWrapper<PurchaseReceipt>()
                    .eq(PurchaseReceipt::getRequestId, requestId)
                    .last("LIMIT 1"));
            if (existing != null)
            {
                return existing.getId();
            }
        }
        receipt.setRequestId(requestId);
        if (!AUDIT_APPROVED.equals(order.getAuditStatus()))
        {
            throw new ServiceException(String.format("采购订单【%s】尚未审批生效，不允许收货", order.getPoNo()));
        }
        if (PO_CLOSED.equals(order.getPoStatus()))
        {
            throw new ServiceException(String.format("采购订单【%s】已关闭，不允许收货", order.getPoNo()));
        }

        Map<Long, PurchaseOrderItem> orderItems = loadOrderItems(order.getId());
        Set<Long> seen = new HashSet<>();
        List<ReceiptLine> lines = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++)
        {
            PurchaseReceiptItem item = items.get(i);
            if (item == null || item.getPoItemId() == null)
            {
                throw new ServiceException(String.format("第 %d 行收货明细必须关联订单明细", i + 1));
            }
            if (!seen.add(item.getPoItemId()))
            {
                throw new ServiceException(String.format("第 %d 行收货明细重复关联同一订单明细", i + 1));
            }
            PurchaseOrderItem orderItem = orderItems.get(item.getPoItemId());
            if (orderItem == null)
            {
                throw new ServiceException(String.format("第 %d 行关联的订单明细不属于采购订单【%s】", i + 1, order.getPoNo()));
            }

            BigDecimal arrival = nvl(item.getArrivalQty());
            BigDecimal qualified = nvl(item.getQualifiedQty());
            BigDecimal unqualified = nvl(item.getUnqualifiedQty());
            BigDecimal rejected = nvl(item.getRejectedQty());
            if (arrival.signum() <= 0)
            {
                throw new ServiceException(String.format("第 %d 行本次到货数量必须大于 0", i + 1));
            }
            if (qualified.signum() < 0 || unqualified.signum() < 0 || rejected.signum() < 0)
            {
                throw new ServiceException(String.format("第 %d 行合格/不合格/拒收数量不能为负", i + 1));
            }
            if (qualified.add(unqualified).add(rejected).compareTo(arrival) != 0)
            {
                throw new ServiceException(String.format("第 %d 行「合格 + 不合格 + 拒收」必须等于本次到货数量", i + 1));
            }
            // 合格数量必须能落到具体库位：缺失时直接拒绝，不允许「已入库但无库存流水」（DEF-003）
            if (qualified.signum() > 0 && item.getWarehouseId() == null)
            {
                throw new ServiceException(String.format("第 %d 行已填合格数量，必须指定入库仓库", i + 1));
            }
            if (qualified.signum() > 0 && item.getLocationId() == null)
            {
                throw new ServiceException(String.format("第 %d 行已填合格数量，必须指定入库库位", i + 1));
            }
            BigDecimal receiveAfter = nvl(orderItem.getReceivedQty()).add(arrival);
            if (receiveAfter.compareTo(nvl(orderItem.getOrderQty())) > 0)
            {
                throw new ServiceException(String.format("第 %d 行本次到货超过订单剩余可收数量", i + 1));
            }
            lines.add(new ReceiptLine(item, orderItem, arrival, qualified));
        }
        // 落单前先校验合格行的入库目的地（存在/启用/层级/单位），错误直接挡在创建阶段，
        // 不再等插入后由库存过账引擎回滚整单（校验口径与引擎一致）
        validateDestinations(lines);

        receipt.setId(null);
        receipt.setReceiptNo(businessCodeService.generate(RULE_GR));
        receipt.setReceiptStatus(RECEIPT_STORED);
        // 供应商以订单为准，避免收货单上的供应商与订单不一致
        receipt.setSupplierId(order.getSupplierId());
        infoFiller.snapshotReceipt(receipt, order);
        if (receipt.getReceiptDate() == null)
        {
            receipt.setReceiptDate(LocalDate.now());
        }

        int lineNo = 10;
        for (ReceiptLine line : lines)
        {
            PurchaseReceiptItem item = line.item();
            item.setId(null);
            item.setLineNo(lineNo);
            // 物料与单位以订单行为准，前端篡改无效
            item.setMaterialId(line.orderItem().getMaterialId());
            item.setUnitId(line.orderItem().getUnitId());
            item.setArrivalQty(line.arrival());
            item.setQualifiedQty(line.qualified());
            item.setUnqualifiedQty(nvl(item.getUnqualifiedQty()));
            item.setRejectedQty(nvl(item.getRejectedQty()));
            lineNo += 10;
        }
        // 先固化行快照与表头金额，再插单头：收货单金额在创建事务内一次写定
        infoFiller.snapshotReceiptItems(items, orderItems);
        infoFiller.snapshotReceiptTotals(receipt, items);
        purchaseReceiptMapper.insert(receipt);
        for (ReceiptLine line : lines)
        {
            line.item().setReceiptId(receipt.getId());
            purchaseReceiptItemMapper.insert(line.item());
        }

        for (ReceiptLine line : lines)
        {
            // 回写必须是「锁内旧累计 + 本次到货」，绝对值会覆盖同订单此前收货的进度
            BigDecimal receivedAfter = nvl(line.orderItem().getReceivedQty()).add(line.arrival());
            BigDecimal qualifiedAfter = nvl(line.orderItem().getQualifiedQty()).add(line.qualified());
            writeBackOrderItem(line.orderItem(), receivedAfter, qualifiedAfter);
        }
        purchaseOrderService.refreshExecutionStatus(order.getId());
        postInventory(receipt, lines, order);
        // 收货确认后把资产类合格行写入待转固池：与收货同事务，入池失败整单回滚
        int pooled = assetCapitalizationService.onReceiptConfirmed(
                buildCapitalizationCommand(receipt, order, items, orderItems));
        if (pooled > 0)
        {
            log.info("收货单[{}]入待转固池 {} 行", receipt.getReceiptNo(), pooled);
        }
        return receipt.getId();
    }

    /**
     * 采购收货联动写库存台账：只入合格数量，不合格与拒收不入账。
     * <p>
     * 同一张收货单可能跨多个仓库，按仓库拆分 InboundCommand 逐仓过账；
     * 合格行的仓库与库位在 createReceipt 已强制校验，此处只做存在性复核，
     * 任一环节校验失败整个事务回滚，避免部分行入库、部分行丢失。
     * 幂等由 inv_transaction.idempotent_key 与单据状态双层保证。
     * </p>
     */
    private void postInventory(PurchaseReceipt receipt, List<ReceiptLine> lines, PurchaseOrder order)
    {
        List<ReceiptLine> qualifiedLines = lines.stream()
                .filter(line -> nvl(line.qualified()).signum() > 0)
                .toList();
        if (qualifiedLines.isEmpty())
        {
            return;
        }

        Map<Long, Material> materials = materialInfoFiller.loadMaterials(qualifiedLines.stream()
                .map(line -> line.item().getMaterialId()).toList());
        Map<Long, String> unitNames = materialInfoFiller.loadUnitNames(qualifiedLines.stream()
                .map(line -> line.item().getUnitId()).toList());

        Map<Long, InboundCommand> commands = new LinkedHashMap<>();
        Map<Long, Site> siteCache = new HashMap<>();
        for (ReceiptLine line : qualifiedLines)
        {
            PurchaseReceiptItem item = line.item();
            Site location = loadSite(siteCache, item.getLocationId());
            if (location == null)
            {
                throw new ServiceException(String.format("收货行（行号 %d）的入库库位不存在或已删除", item.getLineNo()));
            }
            Long zoneId = location.getParentId();
            if (zoneId == null || zoneId == 0L)
            {
                throw new ServiceException(String.format("收货行（行号 %d）的库位未挂在库区下，无法入库", item.getLineNo()));
            }
            String baseUom = unitNames.get(item.getUnitId());
            if (!StringUtils.isNotEmpty(baseUom))
            {
                throw new ServiceException(String.format("收货行（行号 %d）的单位未维护，无法写入库存台账", item.getLineNo()));
            }

            InboundCommand command = commands.computeIfAbsent(item.getWarehouseId(),
                    warehouseId -> buildInboundCommand(receipt, order, warehouseId));
            InboundLine inboundLine = new InboundLine();
            inboundLine.setLineNo(item.getLineNo());
            inboundLine.setDocLineId(item.getId());
            inboundLine.setMaterialId(item.getMaterialId());
            Material material = materials.get(item.getMaterialId());
            if (material != null)
            {
                inboundLine.setMaterialCode(material.getMaterialCode());
                inboundLine.setMaterialName(material.getMaterialName());
                inboundLine.setSpecModel(material.getSpecModel());
            }
            inboundLine.setBaseUnitId(item.getUnitId());
            inboundLine.setBaseUom(baseUom);
            inboundLine.setQty(line.qualified());
            // 入库成本取收货行固化的不含税单价，库存移动加权价与暂估应付同源
            inboundLine.setUnitCost(item.getPrice());
            inboundLine.setZoneSiteId(zoneId);
            inboundLine.setLocationSiteId(item.getLocationId());
            inboundLine.setLotNo(item.getBatchNo());
            command.getLines().add(inboundLine);
        }
        for (InboundCommand command : commands.values())
        {
            inventoryPostingService.postInbound(command);
        }
    }

    private InboundCommand buildInboundCommand(PurchaseReceipt receipt, PurchaseOrder order, Long warehouseSiteId)
    {
        InboundCommand command = new InboundCommand();
        command.setDocType("PURCHASE_RECEIPT");
        command.setDocId(receipt.getId());
        command.setDocNo(receipt.getReceiptNo());
        command.setBizType("RECEIPT");
        command.setSourceDocNo(order.getPoNo());
        command.setSupplierId(receipt.getSupplierId());
        command.setWarehouseSiteId(warehouseSiteId);
        command.setBizDate(receipt.getReceiptDate());
        command.setOperator(SecurityUtils.getUsername());
        return command;
    }

    /**
     * 合格行入库目的地前置校验：仓库、库区、库位必须存在且启用，库位挂在库区下、
     * 库区挂在仓库下（node_path 前缀），单位已维护；错误带行号（第 N 行，N 从 1 起）。
     */
    private void validateDestinations(List<ReceiptLine> lines)
    {
        List<Long> unitIds = new ArrayList<>();
        for (ReceiptLine line : lines)
        {
            if (nvl(line.qualified()).signum() > 0)
            {
                unitIds.add(line.orderItem().getUnitId());
            }
        }
        Map<Long, String> unitNames = materialInfoFiller.loadUnitNames(unitIds);
        Map<Long, Site> cache = new HashMap<>();
        for (int i = 0; i < lines.size(); i++)
        {
            ReceiptLine line = lines.get(i);
            if (nvl(line.qualified()).signum() <= 0)
            {
                continue;
            }
            String rowLabel = String.format("第 %d 行", i + 1);
            PurchaseReceiptItem item = line.item();
            Site warehouse = requireSite(cache, item.getWarehouseId(), rowLabel + "的入库仓库");
            Site location = requireSite(cache, item.getLocationId(), rowLabel + "的入库库位");
            Long zoneId = location.getParentId();
            if (zoneId == null || zoneId == 0L)
            {
                throw new ServiceException(rowLabel + "的入库库位[" + location.getSiteName() + "]未挂在库区下，无法入库");
            }
            Site zone = requireSite(cache, zoneId, rowLabel + "的库区");
            requireUnder(location, zone, rowLabel + "的入库库位");
            requireUnder(zone, warehouse, rowLabel + "的库区");
            if (!StringUtils.isNotEmpty(unitNames.get(line.orderItem().getUnitId())))
            {
                throw new ServiceException(rowLabel + "的单位未维护，无法写入库存台账");
            }
        }
    }

    private Site requireSite(Map<Long, Site> cache, Long siteId, String label)
    {
        if (siteId == null)
        {
            throw new ServiceException(label + "不能为空");
        }
        Site site = loadSite(cache, siteId);
        if (site == null)
        {
            throw new ServiceException(label + "不存在或已删除");
        }
        if (!SITE_ENABLED.equals(site.getStatus()))
        {
            throw new ServiceException(label + "[" + site.getSiteName() + "]已停用");
        }
        return site;
    }

    private void requireUnder(Site child, Site parent, String label)
    {
        String parentPath = parent.getNodePath();
        String childPath = child.getNodePath();
        if (parentPath == null || childPath == null || !childPath.startsWith(parentPath))
        {
            throw new ServiceException(label + "[" + child.getSiteName() + "]不在上级地点["
                    + parent.getSiteName() + "]下，请检查地点树层级");
        }
    }

    private Site loadSite(Map<Long, Site> cache, Long siteId)
    {
        if (siteId == null)
        {
            return null;
        }
        if (cache.containsKey(siteId))
        {
            return cache.get(siteId);
        }
        Site site = siteMapper.selectById(siteId);
        cache.put(siteId, site);
        return site;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cancelReceipt(Long id)
    {
        PurchaseReceipt receipt = purchaseReceiptMapper.selectById(id);
        if (receipt == null)
        {
            throw new ServiceException("采购收货单不存在或已删除");
        }
        // CNERP 历史导入单：数量从未回写订单行与库存台账，作废会把 f450 已同步的订单进度扣乱
        if (StringUtils.isNotEmpty(receipt.getCCode()))
        {
            throw new ServiceException("CNERP 历史导入单不支持作废");
        }
        // 先锁订单头再重读收货单：并发收货/作废在同一订单上排队，
        // 重读保证单状态与订单累计数量都是锁内最新值
        PurchaseOrder order = purchaseOrderMapper.selectByIdForUpdate(receipt.getPoId());
        if (order == null)
        {
            throw new ServiceException("关联采购订单不存在或已删除");
        }
        receipt = purchaseReceiptMapper.selectById(id);
        if (receipt == null)
        {
            throw new ServiceException("采购收货单不存在或已删除");
        }
        if (RECEIPT_CANCELLED.equals(receipt.getReceiptStatus()))
        {
            return 1;
        }
        if (!RECEIPT_STORED.equals(receipt.getReceiptStatus()))
        {
            throw new ServiceException("仅已入库的收货单允许作废");
        }
        if (PO_CLOSED.equals(order.getPoStatus()))
        {
            throw new ServiceException(String.format("采购订单【%s】已关闭，不允许作废收货单", order.getPoNo()));
        }

        // 已转固的收货单不允许作废：待转固池行与资产卡已脱离收货单，作废会让溯源链断裂
        assetCapitalizationService.onReceiptCancelled(id);

        // 先冲销库存：按原入库流水逐行写红字 OUT（幂等键 REVERSE:原流水号）；
        // 结存已被出库/预占占用时冲销失败，整单作废回滚，保证库存与订单数量账实一致
        inventoryPostingService.reverseInbound(id, SecurityUtils.getUsername());

        Map<Long, PurchaseOrderItem> orderItems = loadOrderItems(order.getId());
        for (PurchaseReceiptItem item : selectItems(id))
        {
            PurchaseOrderItem orderItem = orderItems.get(item.getPoItemId());
            if (orderItem == null)
            {
                continue;
            }
            BigDecimal received = nvl(orderItem.getReceivedQty()).subtract(nvl(item.getArrivalQty()));
            if (received.signum() < 0)
            {
                throw new ServiceException(String.format("订单明细（行号 %d）累计到货不足，无法作废该收货单",
                        orderItem.getLineNo()));
            }
            BigDecimal qualified = nvl(orderItem.getQualifiedQty()).subtract(nvl(item.getQualifiedQty()));
            writeBackOrderItem(orderItem, received, qualified.max(BigDecimal.ZERO));
        }

        PurchaseReceipt update = new PurchaseReceipt();
        update.setId(id);
        update.setReceiptStatus(RECEIPT_CANCELLED);
        purchaseReceiptMapper.updateById(update);
        purchaseOrderService.refreshExecutionStatus(order.getId());
        return 1;
    }

    /**
     * 回写订单行：累计到货/合格取绝对值，行状态按「到货 vs 订购」重新落
     */
    private void writeBackOrderItem(PurchaseOrderItem orderItem, BigDecimal receivedQty, BigDecimal qualifiedQty)
    {
        String lineStatus;
        if (receivedQty.signum() <= 0)
        {
            lineStatus = LINE_WAITING;
        }
        else if (receivedQty.compareTo(nvl(orderItem.getOrderQty())) >= 0)
        {
            lineStatus = LINE_DONE;
        }
        else
        {
            lineStatus = LINE_PARTIAL;
        }
        PurchaseOrderItem update = new PurchaseOrderItem();
        update.setId(orderItem.getId());
        update.setReceivedQty(receivedQty);
        update.setQualifiedQty(qualifiedQty);
        update.setLineStatus(lineStatus);
        purchaseOrderItemMapper.updateById(update);
        // 同一次收货内同一订单行只会出现一次（已做重复校验），此处同步内存值供后续行复用
        orderItem.setReceivedQty(receivedQty);
        orderItem.setQualifiedQty(qualifiedQty);
        orderItem.setLineStatus(lineStatus);
    }

    /** 列表页回填采购订单号（收货单只存 po_id） */
    private void fillPoNos(List<PurchaseReceipt> receipts)
    {
        if (receipts == null || receipts.isEmpty())
        {
            return;
        }
        Set<Long> poIds = new HashSet<>();
        for (PurchaseReceipt receipt : receipts)
        {
            if (receipt.getPoId() != null)
            {
                poIds.add(receipt.getPoId());
            }
        }
        if (poIds.isEmpty())
        {
            return;
        }
        List<PurchaseOrder> orders = purchaseOrderMapper.selectByIds(poIds);
        Map<Long, String> poNoMap = new HashMap<>(orders.size());
        for (PurchaseOrder order : orders)
        {
            poNoMap.put(order.getId(), order.getPoNo());
        }
        for (PurchaseReceipt receipt : receipts)
        {
            receipt.setPoNo(poNoMap.get(receipt.getPoId()));
        }
    }

    private List<PurchaseReceiptItem> selectItems(Long receiptId)
    {
        return purchaseReceiptItemMapper.selectList(new LambdaQueryWrapper<PurchaseReceiptItem>()
                .eq(PurchaseReceiptItem::getReceiptId, receiptId)
                .orderByAsc(PurchaseReceiptItem::getLineNo)
                .orderByAsc(PurchaseReceiptItem::getId));
    }

    private Map<Long, PurchaseOrderItem> loadOrderItems(Long poId)
    {
        List<PurchaseOrderItem> items = purchaseOrderItemMapper.selectList(
                new LambdaQueryWrapper<PurchaseOrderItem>().eq(PurchaseOrderItem::getPoId, poId));
        Map<Long, PurchaseOrderItem> map = new HashMap<>(items.size());
        for (PurchaseOrderItem item : items)
        {
            map.put(item.getId(), item);
        }
        return map;
    }

    private BigDecimal nvl(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO : value;
    }

    /**
     * 组装待转固入参：只收资产类且合格量大于 0 的收货行。
     * <p>单价与资产大类以订单行为准（收货行无价，不信任前端）；物料/规格快照必须另查物料主档：
     * `PurchaseOrderItem.materialCode/materialName/specModel/unitName` 都是 `@TableField(exist = false)`，
     * `loadOrderItems` 直接 `selectList` 不会回填，把它们当作数据源只会得到一串 null。
     * 单位名取订单行的采购计量单位，与收货单展示同口径。</p>
     */
    AssetCapitalizationSourceCommand buildCapitalizationCommand(PurchaseReceipt receipt,
            PurchaseOrder order, List<PurchaseReceiptItem> items, Map<Long, PurchaseOrderItem> orderItems)
    {
        AssetCapitalizationSourceCommand command = new AssetCapitalizationSourceCommand();
        command.setReceiptId(receipt.getId());
        command.setReceiptNo(receipt.getReceiptNo());
        command.setReceiptDate(receipt.getReceiptDate());
        command.setSupplierId(order.getSupplierId());
        // 供应商名称是池行与资产-采购关系上的快照，收货单本身只存 ID，必须走主档查一次
        Supplier supplier = order.getSupplierId() == null ? null
                : infoFiller.loadSuppliers(List.of(order.getSupplierId())).get(order.getSupplierId());
        command.setSupplierName(supplier == null ? null : supplier.getSupplierName());
        command.setPoId(order.getId());
        command.setPoNo(order.getPoNo());

        // 物料快照以主档为准（订单行上的展示字段是 exist=false，不参与落库）
        List<PurchaseOrderItem> assetItems = orderItems.values().stream()
                .filter(orderItem -> "1".equals(orderItem.getAssetFlag())).toList();
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(assetItems.stream()
                .map(PurchaseOrderItem::getMaterialId).filter(Objects::nonNull).distinct().toList());
        Map<Long, String> unitNames = materialInfoFiller.loadUnitNames(assetItems.stream()
                .map(PurchaseOrderItem::getUnitId).filter(Objects::nonNull).distinct().toList());

        List<AssetCapitalizationSourceCommand.Line> lines = new ArrayList<>();
        for (PurchaseReceiptItem item : items)
        {
            PurchaseOrderItem orderItem = orderItems.get(item.getPoItemId());
            if (orderItem == null || !"1".equals(orderItem.getAssetFlag()))
            {
                continue;
            }
            BigDecimal qualified = item.getQualifiedQty() == null ? BigDecimal.ZERO
                    : item.getQualifiedQty().setScale(4, RoundingMode.HALF_UP);
            if (qualified.signum() <= 0)
            {
                continue;
            }
            Material material = materials.get(orderItem.getMaterialId());
            AssetCapitalizationSourceCommand.Line line = new AssetCapitalizationSourceCommand.Line();
            line.setReceiptItemId(item.getId());
            line.setPoItemId(orderItem.getId());
            line.setMaterialId(orderItem.getMaterialId());
            line.setMaterialCode(material == null ? null : material.getMaterialCode());
            line.setMaterialName(material == null ? null : material.getMaterialName());
            line.setSpecModel(material == null ? null : material.getSpecModel());
            line.setUnitName(orderItem.getUnitId() == null ? null : unitNames.get(orderItem.getUnitId()));
            line.setQualifiedQty(qualified);
            // 池列是 decimal(18,4)，订单行是 decimal(18,6)：显式舍入，不交给 MySQL 隐式转换
            line.setUnitPrice(orderItem.getUnitPrice() == null ? null
                    : orderItem.getUnitPrice().setScale(4, RoundingMode.HALF_UP));
            line.setAssetCategory(orderItem.getAssetCategory());
            lines.add(line);
        }
        command.setLines(lines);
        return command;
    }

    /** 收货行：入参明细 + 关联订单行 + 归一后的到货/合格数量 */
    private record ReceiptLine(PurchaseReceiptItem item, PurchaseOrderItem orderItem,
            BigDecimal arrival, BigDecimal qualified)
    {
    }
}
