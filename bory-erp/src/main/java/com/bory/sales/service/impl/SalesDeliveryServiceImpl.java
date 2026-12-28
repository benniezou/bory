package com.bory.sales.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.inventory.domain.InventoryIssue;
import com.bory.inventory.domain.InventoryIssueItem;
import com.bory.inventory.domain.InventoryReservation;
import com.bory.inventory.mapper.InventoryReservationMapper;
import com.bory.inventory.service.IInventoryIssueService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.sales.domain.SalesDelivery;
import com.bory.sales.domain.SalesDeliveryLine;
import com.bory.sales.domain.SalesOrder;
import com.bory.sales.domain.SalesOrderLine;
import com.bory.sales.mapper.SalesDeliveryLineMapper;
import com.bory.sales.mapper.SalesDeliveryMapper;
import com.bory.sales.mapper.SalesOrderLineMapper;
import com.bory.sales.mapper.SalesOrderMapper;
import com.bory.sales.service.ISalesDeliveryService;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 销售发货服务实现
 * <p>
 * 建单只落拣货行（库区/库位/批次/预占），不动库存；过账时把发货行翻译成
 * issue_type=SALES_OUT 的出库单，交给 IInventoryIssueService 创建并过账，
 * 出库引擎按 reservation_id 核销预占，随后回写订单行与订单执行状态。
 * 待拣货可直接改量（重建明细）；已出库走红冲：库存红字回补、预占退回、
 * 订单已发数量回滚，历史流水与发货明细均不覆盖。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@Service
public class SalesDeliveryServiceImpl implements ISalesDeliveryService
{
    private static final Logger log = LoggerFactory.getLogger(SalesDeliveryServiceImpl.class);

    /** 编码规则：销售发货单 */
    private static final String RULE_CODE = "SALES_DELIVERY";

    private static final String DELIVERY_DRAFT = "DRAFT";

    private static final String DELIVERY_POSTED = "POSTED";

    private static final String DELIVERY_CANCELLED = "CANCELLED";

    private static final String DELIVERY_REVERSED = "REVERSED";

    private static final String ORDER_APPROVED = "APPROVED";

    private static final String ORDER_PARTIAL_DELIVERED = "PARTIAL_DELIVERED";

    private static final String ORDER_COMPLETED = "COMPLETED";

    private static final String LINE_PARTIAL = "PARTIAL";

    private static final String LINE_OPEN = "OPEN";

    private static final String LINE_CLOSED = "CLOSED";

    private static final String LINE_CANCELLED = "CANCELLED";

    private static final String RESV_ACTIVE = "ACTIVE";

    private static final String RESV_PARTIAL = "PARTIAL";

    private static final String STOCK_AVAILABLE = "AVAILABLE";

    private static final String SITE_ENABLED = "ENABLED";

    private static final String SOURCE_DOC_TYPE = "SALES_ORDER";

    private static final String ISSUE_TYPE = "SALES_OUT";

    private static final BigDecimal ZERO6 = BigDecimal.ZERO.setScale(6);

    @Autowired
    private SalesDeliveryMapper deliveryMapper;

    @Autowired
    private SalesDeliveryLineMapper deliveryLineMapper;

    @Autowired
    private SalesOrderMapper orderMapper;

    @Autowired
    private SalesOrderLineMapper orderLineMapper;

    @Autowired
    private InventoryReservationMapper reservationMapper;

    @Autowired
    private IInventoryIssueService issueService;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<SalesDelivery> selectDeliveryPage(Page<SalesDelivery> page, SalesDelivery query)
    {
        SalesDelivery q = query == null ? new SalesDelivery() : query;
        LambdaQueryWrapper<SalesDelivery> wrapper = new LambdaQueryWrapper<SalesDelivery>()
                .like(StringUtils.hasText(q.getDeliveryNo()), SalesDelivery::getDeliveryNo, q.getDeliveryNo())
                .like(StringUtils.hasText(q.getOrderNo()), SalesDelivery::getOrderNo, q.getOrderNo())
                .like(StringUtils.hasText(q.getCustomerName()), SalesDelivery::getCustomerName, q.getCustomerName())
                .eq(StringUtils.hasText(q.getDeliveryStatus()), SalesDelivery::getDeliveryStatus,
                        q.getDeliveryStatus())
                .eq(q.getOrderId() != null, SalesDelivery::getOrderId, q.getOrderId())
                .eq(q.getCustomerId() != null, SalesDelivery::getCustomerId, q.getCustomerId())
                .eq(q.getWarehouseSiteId() != null, SalesDelivery::getWarehouseSiteId, q.getWarehouseSiteId())
                .orderByDesc(SalesDelivery::getGmtCreate)
                .orderByDesc(SalesDelivery::getId);
        return deliveryMapper.selectPage(page, wrapper);
    }

    @Override
    public SalesDelivery selectDeliveryById(Long id)
    {
        SalesDelivery delivery = deliveryMapper.selectById(id);
        if (delivery == null)
        {
            throw new ServiceException("发货单不存在或已删除");
        }
        delivery.setLines(selectLines(id));
        return delivery;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createDelivery(SalesDelivery delivery, String operator)
    {
        if (delivery == null)
        {
            throw new ServiceException("发货单不能为空");
        }
        if (delivery.getOrderId() == null)
        {
            throw new ServiceException("请选择销售订单");
        }
        SalesOrder order = lockOrder(delivery.getOrderId());
        if (!ORDER_APPROVED.equals(order.getOrderStatus())
                && !ORDER_PARTIAL_DELIVERED.equals(order.getOrderStatus()))
        {
            throw new ServiceException("仅已审核或部分发货的销售订单可创建发货单");
        }
        Site warehouse = requireSite(order.getWarehouseSiteId(), "发货仓库");

        Map<Long, SalesOrderLine> orderLineMap = loadOrderLines(order.getId());

        delivery.setOrderNo(order.getOrderNo());
        delivery.setCustomerId(order.getCustomerId());
        delivery.setCustomerCode(order.getCustomerCode());
        delivery.setCustomerName(order.getCustomerName());
        delivery.setWarehouseSiteId(warehouse.getId());
        delivery.setWarehouseName(warehouse.getSiteName());
        if (!StringUtils.hasText(delivery.getReceiverName()))
        {
            delivery.setReceiverName(order.getReceiverName());
            delivery.setReceiverPhone(order.getReceiverPhone());
            delivery.setShippingAddress(order.getShippingAddress());
        }
        if (delivery.getPlannedShipDate() == null)
        {
            delivery.setPlannedShipDate(LocalDate.now());
        }

        BigDecimal totalShipQty = prepareLines(order.getId(), orderLineMap, warehouse, delivery.getLines());

        delivery.setId(null);
        delivery.setDeliveryNo(businessCodeService.generate(RULE_CODE));
        delivery.setDeliveryStatus(DELIVERY_DRAFT);
        delivery.setTotalShipQty(totalShipQty);
        delivery.setActualShipTime(null);
        delivery.setStockDocId(null);
        delivery.setStockDocNo(null);
        delivery.setCreateBy(operator);
        delivery.setUpdateBy(operator);
        deliveryMapper.insert(delivery);

        saveLines(delivery.getId(), delivery.getLines(), operator);
        return delivery.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateDelivery(Long id, SalesDelivery delivery, String operator)
    {
        if (delivery == null)
        {
            throw new ServiceException("发货单不能为空");
        }
        SalesDelivery existing = lockDelivery(id);
        if (DELIVERY_POSTED.equals(existing.getDeliveryStatus()))
        {
            throw new ServiceException("已出库的发货单不能改量，请先红冲后重新发货");
        }
        if (!DELIVERY_DRAFT.equals(existing.getDeliveryStatus()))
        {
            throw new ServiceException("已作废或已红冲的发货单不能改量");
        }
        if (delivery.getOrderId() != null && !existing.getOrderId().equals(delivery.getOrderId()))
        {
            throw new ServiceException("发货单不允许更换关联的销售订单");
        }
        SalesOrder order = lockOrder(existing.getOrderId());
        if (!ORDER_APPROVED.equals(order.getOrderStatus())
                && !ORDER_PARTIAL_DELIVERED.equals(order.getOrderStatus()))
        {
            throw new ServiceException("仅已审核或部分发货的销售订单可修改发货单");
        }
        Site warehouse = requireSite(order.getWarehouseSiteId(), "发货仓库");
        Map<Long, SalesOrderLine> orderLineMap = loadOrderLines(order.getId());
        BigDecimal totalShipQty = prepareLines(order.getId(), orderLineMap, warehouse, delivery.getLines());

        SalesDelivery update = new SalesDelivery();
        update.setId(existing.getId());
        update.setReceiverName(StringUtils.hasText(delivery.getReceiverName())
                ? delivery.getReceiverName() : existing.getReceiverName());
        update.setReceiverPhone(StringUtils.hasText(delivery.getReceiverPhone())
                ? delivery.getReceiverPhone() : existing.getReceiverPhone());
        update.setShippingAddress(StringUtils.hasText(delivery.getShippingAddress())
                ? delivery.getShippingAddress() : existing.getShippingAddress());
        update.setCarrierName(delivery.getCarrierName());
        update.setTrackingNo(delivery.getTrackingNo());
        update.setPlannedShipDate(delivery.getPlannedShipDate() == null
                ? existing.getPlannedShipDate() : delivery.getPlannedShipDate());
        update.setRemark(delivery.getRemark());
        update.setTotalShipQty(totalShipQty);
        update.setUpdateBy(operator);
        // 条件更新：并发过账/作废后状态已不是 DRAFT 时拒绝覆盖
        int rows = deliveryMapper.update(update, new LambdaUpdateWrapper<SalesDelivery>()
                .eq(SalesDelivery::getId, existing.getId())
                .eq(SalesDelivery::getDeliveryStatus, DELIVERY_DRAFT));
        if (rows == 0)
        {
            throw new ServiceException("发货单状态已变化，请刷新后重试");
        }

        deliveryLineMapper.deleteByDeliveryIdPhysical(existing.getId());
        saveLines(existing.getId(), delivery.getLines(), operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int postDelivery(Long id, String operator)
    {
        SalesDelivery delivery = lockDelivery(id);
        if (DELIVERY_POSTED.equals(delivery.getDeliveryStatus()))
        {
            return 0;
        }
        if (!DELIVERY_DRAFT.equals(delivery.getDeliveryStatus()))
        {
            throw new ServiceException("仅待拣货状态的发货单允许过账");
        }
        SalesOrder order = lockOrder(delivery.getOrderId());
        List<SalesDeliveryLine> lines = selectLines(id);
        if (lines.isEmpty())
        {
            throw new ServiceException("发货单没有明细行，不能过账");
        }

        InventoryIssue issue = new InventoryIssue();
        issue.setIssueType(ISSUE_TYPE);
        issue.setSourceDocType("SALES_DELIVERY");
        issue.setSourceDocId(delivery.getId());
        issue.setSourceDocNo(delivery.getDeliveryNo());
        issue.setReceivingDept(delivery.getCustomerName());
        issue.setWarehouseSiteId(delivery.getWarehouseSiteId());
        issue.setIssueDate(LocalDate.now());
        issue.setHandlerName(operator);
        issue.setRemark("销售发货单 " + delivery.getDeliveryNo());
        List<InventoryIssueItem> items = new ArrayList<>();
        for (SalesDeliveryLine line : lines)
        {
            InventoryIssueItem item = new InventoryIssueItem();
            item.setMaterialId(line.getMaterialId());
            item.setIssueQty(line.getShipQty());
            item.setLotNo(line.getLotNo());
            item.setStockStatus(line.getStockStatus());
            item.setZoneSiteId(line.getZoneSiteId());
            item.setLocationSiteId(line.getLocationSiteId());
            item.setReservationId(line.getReservationId());
            items.add(item);
        }
        issue.setItems(items);
        Long issueId = issueService.createIssue(issue, operator);
        int written = issueService.postIssue(issueId, operator);

        SalesDelivery update = new SalesDelivery();
        update.setId(delivery.getId());
        update.setDeliveryStatus(DELIVERY_POSTED);
        update.setStockDocId(issueId);
        update.setStockDocNo(issue.getIssueNo());
        update.setActualShipTime(LocalDateTime.now());
        update.setUpdateBy(operator);
        deliveryMapper.updateById(update);

        Map<Long, BigDecimal> shippedByOrderLine = new HashMap<>();
        for (SalesDeliveryLine line : lines)
        {
            shippedByOrderLine.merge(line.getOrderLineId(), nvl(line.getShipQty()), BigDecimal::add);
        }
        for (Map.Entry<Long, BigDecimal> entry : shippedByOrderLine.entrySet())
        {
            SalesOrderLine orderLine = orderLineMapper.selectById(entry.getKey());
            if (orderLine == null)
            {
                throw new ServiceException("发货明细关联的订单行不存在或已删除");
            }
            BigDecimal delivered = nvl(orderLine.getDeliveredQty()).add(entry.getValue());
            SalesOrderLine lineUpdate = new SalesOrderLine();
            lineUpdate.setId(orderLine.getId());
            lineUpdate.setDeliveredQty(delivered);
            lineUpdate.setLineStatus(delivered.compareTo(nvl(orderLine.getOrderQty())) >= 0
                    ? LINE_CLOSED : LINE_PARTIAL);
            lineUpdate.setUpdateBy(operator);
            orderLineMapper.updateById(lineUpdate);
        }

        boolean completed = true;
        List<SalesOrderLine> allLines = orderLineMapper.selectList(new LambdaQueryWrapper<SalesOrderLine>()
                .eq(SalesOrderLine::getOrderId, order.getId()));
        for (SalesOrderLine orderLine : allLines)
        {
            if (LINE_CANCELLED.equals(orderLine.getLineStatus()))
            {
                continue;
            }
            if (nvl(orderLine.getDeliveredQty()).compareTo(nvl(orderLine.getOrderQty())) < 0)
            {
                completed = false;
                break;
            }
        }
        SalesOrder orderUpdate = new SalesOrder();
        orderUpdate.setId(order.getId());
        orderUpdate.setOrderStatus(completed ? ORDER_COMPLETED : ORDER_PARTIAL_DELIVERED);
        orderUpdate.setUpdateBy(operator);
        orderMapper.updateById(orderUpdate);
        return written;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int reverseDelivery(Long id, String operator)
    {
        return reverseDelivery(id, null, null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int reverseDelivery(Long id, String version, String reason, String operator)
    {
        SalesDelivery delivery = lockDelivery(id);
        if (DELIVERY_REVERSED.equals(delivery.getDeliveryStatus()))
        {
            return 0;
        }
        if (!DELIVERY_POSTED.equals(delivery.getDeliveryStatus()))
        {
            throw new ServiceException("仅已出库的发货单允许红冲");
        }
        String expectedVersion = StringUtils.hasText(version) ? version.trim() : null;
        checkReverseVersion(delivery, expectedVersion);
        if (delivery.getStockDocId() == null)
        {
            throw new ServiceException("发货单缺少库存出库单关联，无法红冲");
        }
        if (StringUtils.hasText(reason))
        {
            log.info("销售发货红冲：id={}，deliveryNo={}，operator={}，reason={}",
                    id, delivery.getDeliveryNo(), operator, reason.trim());
        }
        // 数据库条件更新先抢占红冲状态：状态非 POSTED 或版本不一致时 0 行，阻断后续库存/订单副作用
        int marked = deliveryMapper.markReversedIfPosted(delivery.getId(), expectedVersion, operator);
        if (marked != 1)
        {
            throw new ServiceException("发货单已被他人修改或处理，请刷新后重试", HttpStatus.CONFLICT);
        }
        SalesOrder order = lockOrder(delivery.getOrderId());

        // 库存侧先红字回补并恢复预占，再回滚订单执行进度
        int written = issueService.reverseIssue(delivery.getStockDocId(), operator);

        Map<Long, BigDecimal> reversedByOrderLine = new HashMap<>();
        for (SalesDeliveryLine line : selectLines(id))
        {
            reversedByOrderLine.merge(line.getOrderLineId(), nvl(line.getShipQty()), BigDecimal::add);
        }
        for (Map.Entry<Long, BigDecimal> entry : reversedByOrderLine.entrySet())
        {
            SalesOrderLine orderLine = orderLineMapper.selectById(entry.getKey());
            if (orderLine == null)
            {
                throw new ServiceException("发货明细关联的订单行不存在或已删除");
            }
            BigDecimal delivered = nvl(orderLine.getDeliveredQty()).subtract(entry.getValue())
                    .max(BigDecimal.ZERO);
            SalesOrderLine lineUpdate = new SalesOrderLine();
            lineUpdate.setId(orderLine.getId());
            lineUpdate.setDeliveredQty(delivered);
            lineUpdate.setLineStatus(LINE_CANCELLED.equals(orderLine.getLineStatus()) ? LINE_CANCELLED
                    : (delivered.signum() <= 0 ? LINE_OPEN
                            : (delivered.compareTo(nvl(orderLine.getOrderQty())) >= 0
                                    ? LINE_CLOSED : LINE_PARTIAL)));
            lineUpdate.setUpdateBy(operator);
            orderLineMapper.updateById(lineUpdate);
        }

        SalesOrder orderUpdate = new SalesOrder();
        orderUpdate.setId(order.getId());
        orderUpdate.setOrderStatus(resolveOrderStatus(order.getId()));
        orderUpdate.setUpdateBy(operator);
        orderMapper.updateById(orderUpdate);
        return written;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelDelivery(Long id, String operator)
    {
        SalesDelivery delivery = lockDelivery(id);
        if (DELIVERY_CANCELLED.equals(delivery.getDeliveryStatus()))
        {
            return;
        }
        if (!DELIVERY_DRAFT.equals(delivery.getDeliveryStatus()))
        {
            throw new ServiceException("已出库的发货单不能作废");
        }
        SalesDelivery update = new SalesDelivery();
        update.setId(id);
        update.setDeliveryStatus(DELIVERY_CANCELLED);
        update.setUpdateBy(operator);
        deliveryMapper.updateById(update);
    }

    /**
     * 订单行按 ID 建索引，供发货行归属校验。
     */
    private Map<Long, SalesOrderLine> loadOrderLines(Long orderId)
    {
        List<SalesOrderLine> orderLines = orderLineMapper.selectList(new LambdaQueryWrapper<SalesOrderLine>()
                .eq(SalesOrderLine::getOrderId, orderId)
                .orderByAsc(SalesOrderLine::getLineNo));
        Map<Long, SalesOrderLine> orderLineMap = new HashMap<>();
        for (SalesOrderLine orderLine : orderLines)
        {
            orderLineMap.put(orderLine.getId(), orderLine);
        }
        return orderLineMap;
    }

    /**
     * 发货行校验与回填：归属、数量、拣货维度、批次、预占逐行核对。
     * <p>
     * 同一预占被本单多行引用时按累计用量判定余量，避免逐行各自通过后合计超发。
     * 建单与改量共用本方法，保证两处口径一致。
     * </p>
     *
     * @return 本单发货总数量
     */
    private BigDecimal prepareLines(Long orderId, Map<Long, SalesOrderLine> orderLineMap, Site warehouse,
                                    List<SalesDeliveryLine> lines)
    {
        if (lines == null || lines.isEmpty())
        {
            throw new ServiceException("发货明细不能为空");
        }
        List<Long> materialIds = new ArrayList<>();
        for (SalesDeliveryLine line : lines)
        {
            if (line != null && line.getOrderLineId() != null)
            {
                SalesOrderLine orderLine = orderLineMap.get(line.getOrderLineId());
                if (orderLine != null)
                {
                    materialIds.add(orderLine.getMaterialId());
                }
            }
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(materialIds);

        Map<Long, BigDecimal> shippedByOrderLine = new HashMap<>();
        Map<Long, BigDecimal> claimedByReservation = new HashMap<>();
        BigDecimal totalShipQty = ZERO6;
        int lineNo = 10;
        for (SalesDeliveryLine line : lines)
        {
            int index = lineNo / 10;
            if (line == null || line.getOrderLineId() == null)
            {
                throw new ServiceException(String.format("第 %d 行订单明细不能为空", index));
            }
            SalesOrderLine orderLine = orderLineMap.get(line.getOrderLineId());
            if (orderLine == null)
            {
                throw new ServiceException(String.format("第 %d 行订单明细不属于当前销售订单", index));
            }
            if (LINE_CANCELLED.equals(orderLine.getLineStatus()))
            {
                throw new ServiceException(String.format("第 %d 行订单明细已取消，不能发货", index));
            }
            if (line.getShipQty() == null || line.getShipQty().signum() <= 0)
            {
                throw new ServiceException(String.format("第 %d 行发货数量必须大于 0", index));
            }
            BigDecimal shipQty = line.getShipQty().setScale(6, RoundingMode.HALF_UP);
            BigDecimal shipped = shippedByOrderLine.merge(orderLine.getId(), shipQty, BigDecimal::add);
            BigDecimal unshipped = nvl(orderLine.getOrderQty()).subtract(nvl(orderLine.getDeliveredQty()));
            if (shipped.compareTo(unshipped) > 0)
            {
                throw new ServiceException(String.format("第 %d 行发货数量超过未发量：未发 %s，本次累计 %s",
                        index, plain(unshipped), plain(shipped)));
            }

            Material material = orderLine.getMaterialId() == null ? null : materials.get(orderLine.getMaterialId());
            if (material == null)
            {
                throw new ServiceException(String.format("第 %d 行物料不存在或已删除", index));
            }
            line.setMaterialId(orderLine.getMaterialId());
            line.setMaterialCode(orderLine.getMaterialCode());
            line.setMaterialName(orderLine.getMaterialName());
            line.setSpecModel(orderLine.getSpecModel());
            line.setBaseUnitId(orderLine.getBaseUnitId());
            line.setBaseUom(orderLine.getBaseUom());
            line.setWarehouseSiteId(warehouse.getId());
            line.setShipQty(shipQty);

            Site zone = requireSite(line.getZoneSiteId(), String.format("第 %d 行拣货库区", index));
            if (!isUnder(zone, warehouse))
            {
                throw new ServiceException(String.format("第 %d 行库区【%s】不属于发货仓库", index, zone.getSiteName()));
            }
            Site location = requireSite(line.getLocationSiteId(), String.format("第 %d 行拣货库位", index));
            if (!isUnder(location, zone))
            {
                throw new ServiceException(String.format("第 %d 行库位【%s】不属于所选库区", index,
                        location.getSiteName()));
            }
            line.setZoneName(zone.getSiteName());
            line.setLocationCode(location.getSiteCode());
            line.setLocationName(location.getSiteName());

            if ("1".equals(material.getIsBatch()))
            {
                if (!StringUtils.hasText(line.getLotNo()))
                {
                    throw new ServiceException(String.format("第 %d 行物料启用批次管理，必须选择批次号", index));
                }
                line.setLotNo(line.getLotNo().trim());
            }
            else
            {
                line.setLotNo("");
            }
            line.setStockStatus(StringUtils.hasText(line.getStockStatus())
                    ? line.getStockStatus().trim() : STOCK_AVAILABLE);
            if (!STOCK_AVAILABLE.equals(line.getStockStatus()))
            {
                throw new ServiceException(String.format("第 %d 行库存状态【%s】不允许发货，仅可用(AVAILABLE)状态可发货",
                        index, line.getStockStatus()));
            }

            InventoryReservation reservation = resolveReservation(orderId, line);
            if (reservation == null)
            {
                throw new ServiceException(String.format(
                        "第 %d 行未找到有效预占：请确认订单审核时该物料已锁库，且拣货库区/库位/批次与预占一致", index));
            }
            BigDecimal claimed = claimedByReservation.merge(reservation.getId(), shipQty, BigDecimal::add);
            BigDecimal reservationRemaining = nvl(reservation.getReservedQty())
                    .subtract(nvl(reservation.getFulfilledQty()));
            if (reservationRemaining.compareTo(claimed) < 0)
            {
                throw new ServiceException(String.format("第 %d 行预占余量不足：预占 %s，本单累计发货 %s",
                        index, plain(reservationRemaining), plain(claimed)));
            }
            line.setReservationId(reservation.getId());

            line.setLineNo(lineNo);
            line.setDeliveryId(null);
            totalShipQty = totalShipQty.add(shipQty);
            lineNo += 10;
        }
        return totalShipQty;
    }

    private void saveLines(Long deliveryId, List<SalesDeliveryLine> lines, String operator)
    {
        for (SalesDeliveryLine line : lines)
        {
            line.setId(null);
            line.setDeliveryId(deliveryId);
            line.setCreateBy(operator);
            line.setUpdateBy(operator);
            deliveryLineMapper.insert(line);
        }
    }

    /**
     * 乐观锁版本校验：客户端传入其列表/详情上看到的 gmtModified 格式化串，
     * 与服务端当前行不一致说明单据已被他人处理（如已红冲/已修改），拒绝本次红冲。
     */
    private void checkReverseVersion(SalesDelivery delivery, String expectedVersion)
    {
        if (!StringUtils.hasText(expectedVersion))
        {
            return;
        }
        Date modified = delivery.getGmtModified();
        String currentVersion = modified == null ? null
                : DateUtils.parseDateToStr(DateUtils.YYYY_MM_DD_HH_MM_SS, modified);
        if (!expectedVersion.equals(currentVersion))
        {
            throw new ServiceException("发货单已被他人修改或处理，请刷新后重试", HttpStatus.CONFLICT);
        }
    }

    /**
     * 红冲后按订单行已发数量重算订单状态：全部未发→已审核，部分→部分发货，全部发完→已完成。
     */
    private String resolveOrderStatus(Long orderId)
    {
        boolean completed = true;
        boolean anyDelivered = false;
        boolean hasActive = false;
        List<SalesOrderLine> allLines = orderLineMapper.selectList(new LambdaQueryWrapper<SalesOrderLine>()
                .eq(SalesOrderLine::getOrderId, orderId));
        for (SalesOrderLine orderLine : allLines)
        {
            if (LINE_CANCELLED.equals(orderLine.getLineStatus()))
            {
                continue;
            }
            hasActive = true;
            BigDecimal delivered = nvl(orderLine.getDeliveredQty());
            if (delivered.signum() > 0)
            {
                anyDelivered = true;
            }
            if (delivered.compareTo(nvl(orderLine.getOrderQty())) < 0)
            {
                completed = false;
            }
        }
        if (!hasActive || !anyDelivered)
        {
            return ORDER_APPROVED;
        }
        return completed ? ORDER_COMPLETED : ORDER_PARTIAL_DELIVERED;
    }

    private List<SalesDeliveryLine> selectLines(Long deliveryId)
    {
        return deliveryLineMapper.selectList(new LambdaQueryWrapper<SalesDeliveryLine>()
                .eq(SalesDeliveryLine::getDeliveryId, deliveryId)
                .orderByAsc(SalesDeliveryLine::getLineNo)
                .orderByAsc(SalesDeliveryLine::getId));
    }

    /**
     * 按订单行 + 拣货维度匹配审核阶段建立的预占；余额维度必须完全一致，
     * 否则出库引擎 settleReservation 会因库位/批次不一致拒绝核销。
     */
    private InventoryReservation resolveReservation(Long orderId, SalesDeliveryLine line)
    {
        List<InventoryReservation> list = reservationMapper.selectList(
                new LambdaQueryWrapper<InventoryReservation>()
                        .eq(InventoryReservation::getSourceDocType, SOURCE_DOC_TYPE)
                        .eq(InventoryReservation::getSourceDocId, orderId)
                        .eq(InventoryReservation::getSourceLineId, line.getOrderLineId())
                        .in(InventoryReservation::getStatus, RESV_ACTIVE, RESV_PARTIAL)
                        .orderByAsc(InventoryReservation::getId));
        for (InventoryReservation reservation : list)
        {
            if (line.getReservationId() != null && !line.getReservationId().equals(reservation.getId()))
            {
                continue;
            }
            if (!equalsLong(line.getZoneSiteId(), reservation.getZoneSiteId())
                    || !equalsLong(line.getLocationSiteId(), reservation.getLocationSiteId())
                    || !equalsText(line.getLotNo(), reservation.getLotNo())
                    || !equalsText(line.getStockStatus(), reservation.getStockStatus()))
            {
                continue;
            }
            return reservation;
        }
        return null;
    }

    private SalesDelivery lockDelivery(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("发货单ID不能为空");
        }
        SalesDelivery delivery = deliveryMapper.selectByIdForUpdate(id);
        if (delivery == null)
        {
            throw new ServiceException("发货单不存在或已删除");
        }
        return delivery;
    }

    private SalesOrder lockOrder(Long id)
    {
        SalesOrder order = id == null ? null : orderMapper.selectByIdForUpdate(id);
        if (order == null)
        {
            throw new ServiceException("销售订单不存在或已删除");
        }
        return order;
    }

    private Site requireSite(Long siteId, String label)
    {
        if (siteId == null)
        {
            throw new ServiceException(label + "不能为空");
        }
        Site site = siteMapper.selectById(siteId);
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

    private boolean equalsLong(Long left, Long right)
    {
        return left == null ? right == null : left.equals(right);
    }

    private boolean equalsText(String left, String right)
    {
        return (left == null ? "" : left).equals(right == null ? "" : right);
    }

    private BigDecimal nvl(BigDecimal value)
    {
        return value == null ? ZERO6 : value;
    }

    private String plain(BigDecimal value)
    {
        return value == null ? "0" : value.stripTrailingZeros().toPlainString();
    }
}
