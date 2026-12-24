package com.bory.outsource.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.dto.InboundCommand;
import com.bory.inventory.domain.dto.InboundLine;
import com.bory.inventory.domain.dto.OutboundCommand;
import com.bory.inventory.domain.dto.OutboundLine;
import com.bory.inventory.service.IInventoryAllocationService;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.outsource.domain.*;
import com.bory.outsource.domain.dto.OsReturnLineDTO;
import com.bory.outsource.domain.dto.OsReturnSaveDTO;
import com.bory.outsource.domain.dto.OutsideStockCommand;
import com.bory.outsource.domain.dto.OutsideStockSegment;
import com.bory.outsource.domain.support.OutsourceOrderRules;
import com.bory.outsource.domain.vo.OsMaterialReturnDetailVO;
import com.bory.outsource.mapper.*;
import com.bory.outsource.service.IOutsourceOrderService;
import com.bory.outsource.service.IOutsourceReturnService;
import com.bory.outsource.service.OutsideStockDomainService;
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
import java.time.ZoneId;
import java.util.*;

/**
 * 委外退补料服务实现。
 * <p>草稿只落单据；确认按类型成对过账：余料退回 = 外协台账 RETURN_OUT + 本厂入库，
 * 客供补发 = 本厂出库 + 外协台账 REPLENISH_IN，不良退修 = 本厂 HOLD 出库并回减订单行收货量。
 * 全部动作在同一事务内完成，任一环节失败整单回滚。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class OutsourceReturnServiceImpl implements IOutsourceReturnService
{
    private static final String RULE_RETURN = "OUTSOURCE_RETURN";

    private static final String DOC_DRAFT = "DRAFT";

    private static final String DOC_CONFIRMED = "CONFIRMED";

    private static final String TYPE_REMAIN_RETURN = "REMAIN_RETURN";

    private static final String TYPE_DEFECT_RETURN = "DEFECT_RETURN";

    private static final String TYPE_REPLENISH_ISSUE = "REPLENISH_ISSUE";

    private static final String SUPPLY_COMPANY = "COMPANY";

    private static final String TXN_RETURN_OUT = "RETURN_OUT";

    private static final String TXN_REPLENISH_IN = "REPLENISH_IN";

    private static final String BIZ_RETURN = "RETURN";

    private static final String BIZ_REPLENISH = "REPLENISH";

    private static final String DOC_TYPE_RETURN = "OUTSOURCE_RETURN";

    private static final String DOC_TYPE_REPLENISH = "OUTSOURCE_REPLENISH";

    private static final String DOC_TYPE_DEFECT_RETURN = "OUTSOURCE_DEFECT_RETURN";

    private static final String ISSUE_CONFIRMED = "CONFIRMED";

    private static final String STOCK_AVAILABLE = "AVAILABLE";

    private static final String STOCK_HOLD = "HOLD";

    private static final String SITE_ZONE = "ZONE";

    private static final String SITE_WAREHOUSE = "WAREHOUSE";

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    @Autowired
    private OsMaterialReturnMapper returnMapper;

    @Autowired
    private OsMaterialReturnDetailMapper returnDetailMapper;

    @Autowired
    private OsOrderMapper orderMapper;

    @Autowired
    private OsOrderDetailMapper orderDetailMapper;

    @Autowired
    private OsOrderMaterialMapper orderMaterialMapper;

    @Autowired
    private OsMaterialIssueMapper issueMapper;

    @Autowired
    private IInventoryAllocationService allocationService;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private IInventoryPostingService postingService;

    @Autowired
    private OutsideStockDomainService outsideStockService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private IOutsourceOrderService orderService;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Override
    public IPage<OsMaterialReturn> selectReturnPage(Page<OsMaterialReturn> page, OsMaterialReturn query)
    {
        OsMaterialReturn q = query == null ? new OsMaterialReturn() : query;
        LambdaQueryWrapper<OsMaterialReturn> wrapper = new LambdaQueryWrapper<OsMaterialReturn>()
                .eq(q.getOrderId() != null, OsMaterialReturn::getOrderId, q.getOrderId())
                .eq(StringUtils.hasText(q.getReturnType()), OsMaterialReturn::getReturnType, q.getReturnType())
                .eq(StringUtils.hasText(q.getReturnStatus()), OsMaterialReturn::getReturnStatus, q.getReturnStatus());
        if (StringUtils.hasText(q.getReturnNo()))
        {
            wrapper.like(OsMaterialReturn::getReturnNo, q.getReturnNo().trim());
        }
        Map<String, Object> params = q.getParams();
        Date begin = toDateSafely(params.get("beginTime"));
        Date end = toDateSafely(params.get("endTime"));
        if (begin != null)
        {
            wrapper.ge(OsMaterialReturn::getReturnDate, toLocalDate(begin));
        }
        if (end != null)
        {
            wrapper.lt(OsMaterialReturn::getReturnDate, toLocalDate(end).plusDays(1));
        }
        wrapper.orderByDesc(OsMaterialReturn::getGmtCreate).orderByDesc(OsMaterialReturn::getId);
        return returnMapper.selectPage(page, wrapper);
    }

    @Override
    public OsMaterialReturnDetailVO selectReturnDetail(Long id)
    {
        OsMaterialReturn materialReturn = requireReturn(id);
        OsMaterialReturnDetailVO vo = new OsMaterialReturnDetailVO();
        vo.setMaterialReturn(materialReturn);
        vo.setDetails(selectDetails(id));
        vo.setOrderMaterials(orderMaterialMapper.selectList(new LambdaQueryWrapper<OsOrderMaterial>()
                .eq(OsOrderMaterial::getOrderId, materialReturn.getOrderId())
                .orderByAsc(OsOrderMaterial::getLineNo)));
        vo.setOrderDetails(orderDetailMapper.selectList(new LambdaQueryWrapper<OsOrderDetail>()
                .eq(OsOrderDetail::getOrderId, materialReturn.getOrderId())
                .orderByAsc(OsOrderDetail::getLineNo)));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveReturn(OsReturnSaveDTO dto, String operator)
    {
        if (dto == null)
        {
            throw new ServiceException("OS_RETURN_SAVE_REQUIRED: 退补料单保存参数不能为空");
        }
        if (!TYPE_REMAIN_RETURN.equals(dto.getReturnType()) && !TYPE_DEFECT_RETURN.equals(dto.getReturnType())
                && !TYPE_REPLENISH_ISSUE.equals(dto.getReturnType()))
        {
            throw new ServiceException("OS_RETURN_TYPE_INVALID: 单据类型只能是 REMAIN_RETURN/DEFECT_RETURN/REPLENISH_ISSUE");
        }
        if (dto.getLines() == null || dto.getLines().isEmpty())
        {
            throw new ServiceException("OS_RETURN_DETAIL_REQUIRED: 退补料单明细不能为空");
        }
        OsMaterialReturn materialReturn;
        OsOrder order;
        boolean create = dto.getId() == null;
        if (create)
        {
            if (dto.getOrderId() == null)
            {
                throw new ServiceException("OS_RETURN_ORDER_REQUIRED: 委外订单不能为空");
            }
            order = lockOrder(dto.getOrderId());
            requireOrderStatus(order);
            materialReturn = new OsMaterialReturn();
            materialReturn.setReturnNo(businessCodeService.generate(RULE_RETURN));
            materialReturn.setOrderId(order.getId());
            materialReturn.setSupplierId(order.getSupplierId());
            materialReturn.setReturnType(dto.getReturnType());
            materialReturn.setReturnStatus(DOC_DRAFT);
            materialReturn.setCreateBy(operator);
        }
        else
        {
            materialReturn = lockReturn(dto.getId());
            if (!DOC_DRAFT.equals(materialReturn.getReturnStatus()))
            {
                throw new ServiceException("OS_RETURN_CONFIRMED_LOCK: 已确认的退补料单不允许修改");
            }
            if (dto.getOrderId() != null && !dto.getOrderId().equals(materialReturn.getOrderId()))
            {
                throw new ServiceException("OS_RETURN_ORDER_IMMUTABLE: 退补料单所属订单不允许变更");
            }
            order = lockOrder(materialReturn.getOrderId());
            requireOrderStatus(order);
            materialReturn.setSupplierId(order.getSupplierId());
            materialReturn.setReturnType(dto.getReturnType());
        }
        materialReturn.setReturnDate(dto.getReturnDate() == null ? LocalDate.now() : dto.getReturnDate());
        Long warehouseId = resolveWarehouse(dto.getWarehouseId(), dto.getReturnType(), order);
        validateWarehouse(warehouseId);
        materialReturn.setWarehouseId(warehouseId);
        // 仅记录业务口径的外协仓；台账桶在确认时取最近一张已确认发料单的 out_warehouse_id
        materialReturn.setOutsideWarehouseId(
                dto.getOutsideWarehouseId() != null ? dto.getOutsideWarehouseId() : order.getOutWarehouseId());
        materialReturn.setRemark(dto.getRemark());
        materialReturn.setUpdateBy(operator);

        Map<Long, OsOrderMaterial> materialById = loadMaterials(order.getId());
        Map<Long, OsOrderDetail> orderDetailById = loadOrderDetails(order.getId());
        List<OsMaterialReturnDetail> details = buildDetails(dto, materialReturn, materialById, orderDetailById);

        if (create)
        {
            returnMapper.insert(materialReturn);
        }
        else
        {
            returnMapper.updateById(materialReturn);
            deleteDetails(materialReturn.getId());
        }
        for (OsMaterialReturnDetail detail : details)
        {
            detail.setReturnId(materialReturn.getId());
            returnDetailMapper.insert(detail);
        }
        return materialReturn.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeReturn(Long id, String operator)
    {
        OsMaterialReturn materialReturn = lockReturn(id);
        if (!DOC_DRAFT.equals(materialReturn.getReturnStatus()))
        {
            throw new ServiceException("OS_RETURN_CONFIRMED_LOCK: 仅草稿退补料单允许删除");
        }
        deleteDetails(id);
        returnMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmReturn(Long id, String operator)
    {
        OsMaterialReturn materialReturn = lockReturn(id);
        if (DOC_CONFIRMED.equals(materialReturn.getReturnStatus()))
        {
            throw new ServiceException("OS_RETURN_CONFIRMED_LOCK: 退补料单已确认，不允许重复操作");
        }
        if (!DOC_DRAFT.equals(materialReturn.getReturnStatus()))
        {
            throw new ServiceException("OS_RETURN_STATUS_INVALID: 仅草稿退补料单允许确认");
        }
        List<OsMaterialReturnDetail> details = selectDetails(id);
        if (details.isEmpty())
        {
            throw new ServiceException("OS_RETURN_DETAIL_REQUIRED: 退补料单明细不能为空");
        }
        OsOrder order = lockOrder(materialReturn.getOrderId());
        requireOrderStatus(order);
        Map<Long, OsOrderMaterial> materialById = loadMaterials(order.getId());

        if (TYPE_REMAIN_RETURN.equals(materialReturn.getReturnType()))
        {
            confirmRemainReturn(materialReturn, order, details, materialById, operator);
        }
        else if (TYPE_REPLENISH_ISSUE.equals(materialReturn.getReturnType()))
        {
            confirmReplenishIssue(materialReturn, order, details, materialById, operator);
        }
        else if (TYPE_DEFECT_RETURN.equals(materialReturn.getReturnType()))
        {
            confirmDefectReturn(materialReturn, order, details, materialById, operator);
        }
        else
        {
            throw new ServiceException("OS_RETURN_TYPE_INVALID: 单据类型只能是 REMAIN_RETURN/DEFECT_RETURN/REPLENISH_ISSUE");
        }

        OsMaterialReturn update = new OsMaterialReturn();
        update.setId(materialReturn.getId());
        update.setReturnStatus(DOC_CONFIRMED);
        update.setConfirmedBy(operator);
        update.setConfirmedTime(new Date());
        update.setUpdateBy(operator);
        returnMapper.updateById(update);
        orderService.refreshOrderStatus(order.getId(), operator);
    }

    /**
     * 余料退回：外协台账 FIFO/指定批次扣减，再按段成本入本厂仓；回写 returned_qty。
     */
    private void confirmRemainReturn(OsMaterialReturn materialReturn, OsOrder order,
            List<OsMaterialReturnDetail> details, Map<Long, OsOrderMaterial> materialById, String operator)
    {
        Long ledgerWarehouseId = requireLedgerWarehouse(order);
        Map<Long, Material> materialMasters = loadReturnMaterials(details);
        InboundCommand inbound = new InboundCommand();
        inbound.setDocType(DOC_TYPE_RETURN);
        inbound.setDocId(materialReturn.getId());
        inbound.setDocNo(materialReturn.getReturnNo());
        inbound.setBizType(DOC_TYPE_RETURN);
        inbound.setSourceDocNo(order.getOrderNo());
        inbound.setSupplierId(materialReturn.getSupplierId());
        inbound.setWarehouseSiteId(requireWarehouse(materialReturn));
        inbound.setBizDate(bizDateOf(materialReturn));
        inbound.setOperator(operator);
        List<InboundLine> inboundLines = new ArrayList<>();
        Map<Long, BigDecimal> returnedQtyByMaterial = new LinkedHashMap<>();
        Map<Long, BigDecimal> remainingReturnable = new LinkedHashMap<>();
        Map<Long, BigDecimal> detailCost = new HashMap<>();
        Map<Long, Long> detailTxn = new HashMap<>();

        for (OsMaterialReturnDetail detail : details)
        {
            OsOrderMaterial material = materialById.get(detail.getOrderMaterialId());
            if (material == null || !SUPPLY_COMPANY.equals(material.getSupplyMode()))
            {
                throw new ServiceException("OS_RETURN_MATERIAL_INVALID: 第 " + detail.getLineNo()
                        + " 行用料不存在、不属于该订单或非本厂供料");
            }
            BigDecimal qty = nz(detail.getQty());
            remainingReturnable.computeIfAbsent(material.getId(),
                    key -> nz(material.getIssuedQty()).subtract(nz(material.getConsumedQty()))
                            .subtract(nz(material.getReturnedQty())));
            ensureRemaining(remainingReturnable, material, qty, detail.getLineNo(), "退料量 ");
            OutsideStockCommand command = buildReturnOutCommand(materialReturn, detail, material, ledgerWarehouseId,
                    operator);
            List<OutsideStockSegment> segments = StringUtils.hasText(normalizeLotNo(detail.getLotNo()))
                    ? outsideStockService.deductByLot(command) : outsideStockService.deductFifo(command);
            if (segments == null || segments.isEmpty())
            {
                throw new ServiceException("OS_RETURN_SEGMENT_EMPTY: 第 " + detail.getLineNo()
                        + " 行外协台账扣减未返回任何批次段");
            }
            BigDecimal costQty = ZERO;
            BigDecimal costAmount = ZERO;
            Long firstTxnId = null;
            for (OutsideStockSegment segment : segments)
            {
                if (firstTxnId == null)
                {
                    firstTxnId = segment.getTxnId();
                }
                costQty = costQty.add(nz(segment.getQty()));
                costAmount = costAmount.add(nz(segment.getQty()).multiply(nz(segment.getUnitCost())));
                inboundLines.add(buildReturnInboundLine(inboundLines.size() + 1, detail, material, segment,
                        materialMasters.get(detail.getMaterialId())));
            }
            detailTxn.put(detail.getId(), firstTxnId);
            detailCost.put(detail.getId(), costQty.signum() == 0 ? ZERO
                    : costAmount.divide(costQty, 6, RoundingMode.HALF_UP));
            returnedQtyByMaterial.merge(material.getId(), qty, BigDecimal::add);
        }
        inbound.setLines(inboundLines);
        int written = postingService.postInbound(inbound);
        checkPostingResult(written, inboundLines.size(), "入库");
        updateDetails(details, detailCost, detailTxn, operator);
        for (Map.Entry<Long, BigDecimal> entry : returnedQtyByMaterial.entrySet())
        {
            OsOrderMaterial material = materialById.get(entry.getKey());
            OsOrderMaterial update = new OsOrderMaterial();
            update.setId(material.getId());
            update.setReturnedQty(nz(material.getReturnedQty()).add(entry.getValue()));
            update.setUpdateBy(operator);
            orderMaterialMapper.updateById(update);
        }
    }

    /**
     * 客供补发：本厂仓 AVAILABLE 出库，再按行成本入外协台账；回写 issued_qty 与加权成本。
     */
    private void confirmReplenishIssue(OsMaterialReturn materialReturn, OsOrder order,
            List<OsMaterialReturnDetail> details, Map<Long, OsOrderMaterial> materialById, String operator)
    {
        Long ledgerWarehouseId = requireLedgerWarehouse(order);
        Long warehouseId = requireWarehouse(materialReturn);
        Map<Long, Material> materialMasters = loadReturnMaterials(details);
        OutboundCommand outbound = new OutboundCommand();
        outbound.setDocType(DOC_TYPE_REPLENISH);
        outbound.setDocId(materialReturn.getId());
        outbound.setDocNo(materialReturn.getReturnNo());
        outbound.setBizType(BIZ_REPLENISH);
        outbound.setSourceDocNo(order.getOrderNo());
        outbound.setWarehouseSiteId(warehouseId);
        outbound.setBizDate(bizDateOf(materialReturn));
        outbound.setOperator(operator);
        List<OutboundLine> outboundLines = new ArrayList<>(details.size());
        Map<Long, BigDecimal> unitCostByDetail = new HashMap<>();
        Map<Long, BigDecimal> issuedQtyByMaterial = new LinkedHashMap<>();
        Map<Long, BigDecimal> issuedCostByMaterial = new LinkedHashMap<>();
        Map<Long, BigDecimal> remainingIssuable = new LinkedHashMap<>();

        for (OsMaterialReturnDetail detail : details)
        {
            OsOrderMaterial material = materialById.get(detail.getOrderMaterialId());
            if (material == null || !SUPPLY_COMPANY.equals(material.getSupplyMode()))
            {
                throw new ServiceException("OS_RETURN_MATERIAL_INVALID: 第 " + detail.getLineNo()
                        + " 行用料不存在、不属于该订单或非本厂供料");
            }
            BigDecimal qty = nz(detail.getQty());
            remainingIssuable.computeIfAbsent(material.getId(),
                    key -> nz(material.getPlanQty()).subtract(nz(material.getIssuedQty()))
                            .add(nz(material.getReturnedQty())));
            ensureRemaining(remainingIssuable, material, qty, detail.getLineNo(), "补发量 ");
            InventoryBalance balance = requireBalance(warehouseId, detail,
                    materialMasters.get(detail.getMaterialId()));
            BigDecimal unitCost = nz(balance.getUnitCost());
            unitCostByDetail.put(detail.getId(), unitCost);
            OutboundLine line = new OutboundLine();
            line.setLineNo(detail.getLineNo());
            line.setDocLineId(detail.getId());
            line.setMaterialId(detail.getMaterialId());
            line.setMaterialCode(detail.getMaterialCode());
            line.setMaterialName(detail.getMaterialName());
            line.setBaseUom(material.getUnitName());
            line.setQty(qty);
            line.setZoneSiteId(detail.getZoneSiteId());
            line.setLocationSiteId(detail.getLocationSiteId());
            line.setLotNo(resolveLotNo(materialMasters.get(detail.getMaterialId()), detail.getLotNo()));
            line.setStockStatus(STOCK_AVAILABLE);
            outboundLines.add(line);
            issuedQtyByMaterial.merge(material.getId(), qty, BigDecimal::add);
            issuedCostByMaterial.merge(material.getId(), qty.multiply(unitCost), BigDecimal::add);
        }
        outbound.setLines(outboundLines);
        int written = postingService.postOutbound(outbound);
        checkPostingResult(written, outboundLines.size(), "出库");

        Map<Long, Long> detailTxn = new HashMap<>();
        for (OsMaterialReturnDetail detail : details)
        {
            OsOrderMaterial material = materialById.get(detail.getOrderMaterialId());
            OutsideStockCommand command = buildReplenishInCommand(materialReturn, detail, material, ledgerWarehouseId,
                    unitCostByDetail.get(detail.getId()), operator);
            Long txnId = outsideStockService.receiveIn(command);
            detailTxn.put(detail.getId(), txnId);
        }
        updateDetails(details, unitCostByDetail, detailTxn, operator);
        for (Map.Entry<Long, BigDecimal> entry : issuedQtyByMaterial.entrySet())
        {
            OsOrderMaterial material = materialById.get(entry.getKey());
            BigDecimal oldQty = nz(material.getIssuedQty());
            BigDecimal addQty = entry.getValue();
            BigDecimal totalQty = oldQty.add(addQty);
            OsOrderMaterial update = new OsOrderMaterial();
            update.setId(material.getId());
            update.setIssuedQty(totalQty);
            update.setUnitCost(totalQty.signum() == 0 ? ZERO
                    : oldQty.multiply(nz(material.getUnitCost())).add(issuedCostByMaterial.get(entry.getKey()))
                            .divide(totalQty, 6, RoundingMode.HALF_UP));
            update.setUpdateBy(operator);
            orderMaterialMapper.updateById(update);
        }
    }

    /**
     * 不良退修：本厂仓 HOLD 出库；不写外协台账、不动 issued_qty，只回减订单行收货量。
     */
    private void confirmDefectReturn(OsMaterialReturn materialReturn, OsOrder order,
            List<OsMaterialReturnDetail> details, Map<Long, OsOrderMaterial> materialById, String operator)
    {
        Long warehouseId = requireWarehouse(materialReturn);
        Map<Long, Material> materialMasters = loadReturnMaterials(details);
        Map<Long, OsOrderDetail> orderDetailById = loadOrderDetails(order.getId());
        Map<Long, List<OsOrderDetail>> detailsByMaterial = new HashMap<>();
        for (OsOrderDetail detail : orderDetailById.values())
        {
            detailsByMaterial.computeIfAbsent(detail.getMaterialId(), key -> new ArrayList<>()).add(detail);
        }
        OutboundCommand outbound = new OutboundCommand();
        outbound.setDocType(DOC_TYPE_DEFECT_RETURN);
        outbound.setDocId(materialReturn.getId());
        outbound.setDocNo(materialReturn.getReturnNo());
        outbound.setBizType(BIZ_RETURN);
        outbound.setSourceDocNo(order.getOrderNo());
        outbound.setWarehouseSiteId(warehouseId);
        outbound.setBizDate(bizDateOf(materialReturn));
        outbound.setOperator(operator);
        List<OutboundLine> outboundLines = new ArrayList<>(details.size());
        Map<Long, BigDecimal> receivedReductionByDetail = new LinkedHashMap<>();

        for (OsMaterialReturnDetail detail : details)
        {
            Long orderDetailId = resolveDefectOrderDetailId(detail, materialById, detailsByMaterial);
            BigDecimal qty = nz(detail.getQty());
            OutboundLine line = new OutboundLine();
            line.setLineNo(detail.getLineNo());
            line.setDocLineId(detail.getId());
            line.setMaterialId(detail.getMaterialId());
            line.setMaterialCode(detail.getMaterialCode());
            line.setMaterialName(detail.getMaterialName());
            OsOrderDetail orderDetail = orderDetailById.get(orderDetailId);
            line.setBaseUom(orderDetail.getUnitName());
            line.setQty(qty);
            line.setZoneSiteId(detail.getZoneSiteId());
            line.setLocationSiteId(detail.getLocationSiteId());
            line.setLotNo(resolveLotNo(materialMasters.get(detail.getMaterialId()), detail.getLotNo()));
            line.setStockStatus(STOCK_HOLD);
            outboundLines.add(line);
            receivedReductionByDetail.merge(orderDetailId, qty, BigDecimal::add);
        }
        // 不良品在本厂仓以 HOLD 状态存放，退修确认按 HOLD 出库是既定业务路径，须显式放行该状态
        outbound.setAllowedStockStatuses(Set.of(STOCK_AVAILABLE, STOCK_HOLD));
        outbound.setLines(outboundLines);
        int written = postingService.postOutbound(outbound);
        checkPostingResult(written, outboundLines.size(), "出库");

        for (Map.Entry<Long, BigDecimal> entry : receivedReductionByDetail.entrySet())
        {
            OsOrderDetail orderDetail = orderDetailById.get(entry.getKey());
            BigDecimal received = nz(orderDetail.getReceivedQty()).subtract(entry.getValue());
            if (received.signum() < 0)
            {
                received = ZERO;
            }
            OsOrderDetail update = new OsOrderDetail();
            update.setId(orderDetail.getId());
            update.setReceivedQty(received);
            update.setUpdateBy(operator);
            orderDetailMapper.updateById(update);
        }
    }

    private Long resolveDefectOrderDetailId(OsMaterialReturnDetail detail,
            Map<Long, OsOrderMaterial> materialById, Map<Long, List<OsOrderDetail>> detailsByMaterial)
    {
        if (detail.getOrderMaterialId() != null)
        {
            OsOrderMaterial material = materialById.get(detail.getOrderMaterialId());
            if (material != null && material.getOrderDetailId() != null)
            {
                return material.getOrderDetailId();
            }
        }
        List<OsOrderDetail> candidates = detailsByMaterial.get(detail.getMaterialId());
        if (candidates == null || candidates.isEmpty())
        {
            throw new ServiceException("OS_RETURN_ORDER_DETAIL_NOT_FOUND: 第 " + detail.getLineNo()
                    + " 行物料[" + detail.getMaterialCode() + "]在该订单下未找到成品行");
        }
        if (candidates.size() > 1)
        {
            throw new ServiceException("OS_RETURN_ORDER_DETAIL_AMBIGUOUS: 第 " + detail.getLineNo()
                    + " 行物料[" + detail.getMaterialCode() + "]对应多条订单行，无法确定回减的收货行");
        }
        return candidates.get(0).getId();
    }

    private List<OsMaterialReturnDetail> buildDetails(OsReturnSaveDTO dto, OsMaterialReturn materialReturn,
            Map<Long, OsOrderMaterial> materialById, Map<Long, OsOrderDetail> orderDetailById)
    {
        List<OsMaterialReturnDetail> details = new ArrayList<>(dto.getLines().size());
        Map<Long, Site> siteCache = new HashMap<>();
        int index = 1;
        for (OsReturnLineDTO line : dto.getLines())
        {
            if (line == null)
            {
                throw new ServiceException("OS_RETURN_DETAIL_INVALID: 第 " + index + " 行明细为空");
            }
            OsMaterialReturnDetail detail = new OsMaterialReturnDetail();
            detail.setLineNo(index);
            OsOrderMaterial material = line.getOrderMaterialId() == null
                    ? null : materialById.get(line.getOrderMaterialId());
            if (TYPE_DEFECT_RETURN.equals(dto.getReturnType()))
            {
                OsOrderDetail orderDetail = resolveDefectSaveOrderDetail(line, material, orderDetailById, index);
                if (material != null && material.getOrderDetailId() != null
                        && !material.getOrderDetailId().equals(orderDetail.getId()))
                {
                    throw new ServiceException("OS_RETURN_ORDER_DETAIL_INVALID: 第 " + index
                            + " 行用料行与所选订单行不匹配");
                }
                if (line.getMaterialId() != null && orderDetail.getMaterialId() != null
                        && !line.getMaterialId().equals(orderDetail.getMaterialId()))
                {
                    throw new ServiceException("OS_RETURN_MATERIAL_INVALID: 第 " + index
                            + " 行物料与所选订单行成品不一致");
                }
                Long linkId = linkMaterialId(materialById, material, orderDetail.getId());
                if (linkId == null && countOrderDetailsByMaterial(orderDetailById, orderDetail.getMaterialId()) > 1)
                {
                    throw new ServiceException("OS_RETURN_ORDER_DETAIL_AMBIGUOUS: 第 " + index
                            + " 行成品行未挂用料行且同物料存在多条订单行，无法固化关联");
                }
                detail.setOrderMaterialId(linkId);
                detail.setMaterialId(orderDetail.getMaterialId());
                if (detail.getMaterialId() == null)
                {
                    throw new ServiceException("OS_RETURN_MATERIAL_INVALID: 第 " + index + " 行订单行物料不能为空");
                }
                detail.setMaterialCode(StringUtils.hasText(orderDetail.getMaterialCode())
                        ? orderDetail.getMaterialCode() : line.getMaterialCode());
                detail.setMaterialName(StringUtils.hasText(orderDetail.getMaterialName())
                        ? orderDetail.getMaterialName() : line.getMaterialName());
                detail.setSpecModel(StringUtils.hasText(orderDetail.getSpecModel())
                        ? orderDetail.getSpecModel() : line.getSpecModel());
            }
            else
            {
                if (material == null || !SUPPLY_COMPANY.equals(material.getSupplyMode()))
                {
                    throw new ServiceException("OS_RETURN_MATERIAL_INVALID: 第 " + index
                            + " 行用料不存在、不属于该订单或非本厂供料");
                }
                detail.setOrderMaterialId(material.getId());
                detail.setMaterialId(material.getMaterialId());
                detail.setMaterialCode(material.getMaterialCode());
                detail.setMaterialName(material.getMaterialName());
                detail.setSpecModel(material.getSpecModel());
            }
            BigDecimal qty = nz(line.getQty());
            if (qty.signum() <= 0)
            {
                throw new ServiceException("OS_RETURN_QTY_INVALID: 第 " + index + " 行数量必须大于 0");
            }
            detail.setQty(qty);
            requireLocation(line.getLocationSiteId(), detail, index, siteCache);
            detail.setLotNo(normalizeLotNo(line.getLotNo()));
            detail.setWarehouseSiteId(materialReturn.getWarehouseId());
            detail.setRemark(line.getRemark());
            detail.setCreateBy(materialReturn.getCreateBy());
            detail.setUpdateBy(materialReturn.getUpdateBy());
            details.add(detail);
            index++;
        }
        return details;
    }

    private OsOrderDetail resolveDefectSaveOrderDetail(OsReturnLineDTO line, OsOrderMaterial material,
            Map<Long, OsOrderDetail> orderDetailById, int index)
    {
        if (line.getOrderDetailId() != null)
        {
            OsOrderDetail orderDetail = orderDetailById.get(line.getOrderDetailId());
            if (orderDetail == null)
            {
                throw new ServiceException("OS_RETURN_ORDER_DETAIL_INVALID: 第 " + index
                        + " 行订单行不存在或不属于该订单");
            }
            return orderDetail;
        }
        if (material != null && material.getOrderDetailId() != null)
        {
            OsOrderDetail orderDetail = orderDetailById.get(material.getOrderDetailId());
            if (orderDetail == null)
            {
                throw new ServiceException("OS_RETURN_ORDER_DETAIL_NOT_FOUND: 第 " + index
                        + " 行用料行关联的订单行不存在");
            }
            return orderDetail;
        }
        Long materialId = line.getMaterialId() != null ? line.getMaterialId()
                : (material == null ? null : material.getMaterialId());
        if (materialId == null)
        {
            throw new ServiceException("OS_RETURN_ORDER_DETAIL_INVALID: 第 " + index
                    + " 行不良退修必须指定订单用料行、订单行或成品物料");
        }
        List<OsOrderDetail> candidates = new ArrayList<>();
        for (OsOrderDetail candidate : orderDetailById.values())
        {
            if (materialId.equals(candidate.getMaterialId()))
            {
                candidates.add(candidate);
            }
        }
        if (candidates.isEmpty())
        {
            throw new ServiceException("OS_RETURN_ORDER_DETAIL_NOT_FOUND: 第 " + index
                    + " 行物料[" + line.getMaterialCode() + "]在该订单下未找到成品行");
        }
        if (candidates.size() > 1)
        {
            throw new ServiceException("OS_RETURN_ORDER_DETAIL_AMBIGUOUS: 第 " + index
                    + " 行物料对应多条订单行，请指定订单行");
        }
        return candidates.get(0);
    }

    private Long linkMaterialId(Map<Long, OsOrderMaterial> materialById, OsOrderMaterial material, Long orderDetailId)
    {
        if (material != null && orderDetailId.equals(material.getOrderDetailId()))
        {
            return material.getId();
        }
        for (OsOrderMaterial candidate : materialById.values())
        {
            if (orderDetailId.equals(candidate.getOrderDetailId()))
            {
                return candidate.getId();
            }
        }
        return null;
    }

    private int countOrderDetailsByMaterial(Map<Long, OsOrderDetail> orderDetailById, Long materialId)
    {
        int count = 0;
        for (OsOrderDetail candidate : orderDetailById.values())
        {
            if (materialId != null && materialId.equals(candidate.getMaterialId()))
            {
                count++;
            }
        }
        return count;
    }

    private void requireLocation(Long locationSiteId, OsMaterialReturnDetail detail, int index,
            Map<Long, Site> siteCache)
    {
        if (locationSiteId == null)
        {
            throw new ServiceException("OS_RETURN_LOCATION_REQUIRED: 第 " + index + " 行库位不能为空");
        }
        Site location = siteCache.computeIfAbsent(locationSiteId, siteMapper::selectById);
        if (location == null)
        {
            throw new ServiceException("OS_RETURN_LOCATION_REQUIRED: 第 " + index + " 行库位不存在");
        }
        Long zoneSiteId = location.getParentId();
        Site zone = zoneSiteId == null ? null : siteCache.computeIfAbsent(zoneSiteId, siteMapper::selectById);
        if (zone == null || !SITE_ZONE.equals(zone.getPrimaryUsage()))
        {
            throw new ServiceException("OS_RETURN_ZONE_INVALID: 第 " + index + " 行库位的上级地点不是用途为 ZONE 的库区");
        }
        detail.setZoneSiteId(zoneSiteId);
        detail.setLocationSiteId(locationSiteId);
    }

    private OutsideStockCommand buildReturnOutCommand(OsMaterialReturn materialReturn,
            OsMaterialReturnDetail detail, OsOrderMaterial material, Long outsideWarehouseId, String operator)
    {
        OutsideStockCommand command = new OutsideStockCommand();
        command.setTxnType(TXN_RETURN_OUT);
        command.setBizType(BIZ_RETURN);
        command.setBizNo(materialReturn.getReturnNo());
        command.setDocId(materialReturn.getId());
        command.setDocLineId(detail.getId());
        command.setOperator(operator);
        command.setWarehouseSiteId(outsideWarehouseId);
        command.setSupplierId(materialReturn.getSupplierId());
        command.setMaterialId(detail.getMaterialId());
        command.setMaterialCode(detail.getMaterialCode());
        command.setMaterialName(detail.getMaterialName());
        command.setSpecModel(detail.getSpecModel());
        command.setUnitId(material.getUnitId());
        command.setUnitName(material.getUnitName());
        // 外协台账沿用单据批次，不走 resolveLotNo（双口径见 BORY-12-0323 裁定）
        command.setLotNo(normalizeLotNo(detail.getLotNo()));
        command.setLocationSiteId(detail.getLocationSiteId());
        command.setQty(nz(detail.getQty()));
        return command;
    }

    private OutsideStockCommand buildReplenishInCommand(OsMaterialReturn materialReturn,
            OsMaterialReturnDetail detail, OsOrderMaterial material, Long outsideWarehouseId, BigDecimal unitCost,
            String operator)
    {
        OutsideStockCommand command = new OutsideStockCommand();
        command.setTxnType(TXN_REPLENISH_IN);
        command.setBizType(BIZ_REPLENISH);
        command.setBizNo(materialReturn.getReturnNo());
        command.setDocId(materialReturn.getId());
        command.setDocLineId(detail.getId());
        command.setOperator(operator);
        command.setWarehouseSiteId(outsideWarehouseId);
        command.setSupplierId(materialReturn.getSupplierId());
        command.setMaterialId(detail.getMaterialId());
        command.setMaterialCode(detail.getMaterialCode());
        command.setMaterialName(detail.getMaterialName());
        command.setSpecModel(detail.getSpecModel());
        command.setUnitId(material.getUnitId());
        command.setUnitName(material.getUnitName());
        // 外协台账沿用单据批次，不走 resolveLotNo（双口径见 BORY-12-0323 裁定）
        command.setLotNo(normalizeLotNo(detail.getLotNo()));
        command.setLocationSiteId(detail.getLocationSiteId());
        command.setQty(nz(detail.getQty()));
        command.setUnitCost(unitCost);
        return command;
    }

    private InboundLine buildReturnInboundLine(int lineNo, OsMaterialReturnDetail detail, OsOrderMaterial material,
            OutsideStockSegment segment, Material materialMaster)
    {
        InboundLine line = new InboundLine();
        line.setLineNo(lineNo);
        line.setDocLineId(detail.getId());
        line.setMaterialId(detail.getMaterialId());
        line.setMaterialCode(detail.getMaterialCode());
        line.setMaterialName(detail.getMaterialName());
        line.setSpecModel(detail.getSpecModel());
        line.setBaseUnitId(material.getUnitId());
        line.setBaseUom(material.getUnitName());
        line.setQty(nz(segment.getQty()));
        line.setZoneSiteId(detail.getZoneSiteId());
        line.setLocationSiteId(detail.getLocationSiteId());
        // 入库批次以物料主档 is_batch 为准，与出库同口径；不管控批次物料清空批次号，避免产生无法核销的带批次余额
        line.setLotNo(resolveLotNo(materialMaster, StringUtils.hasText(segment.getLotNo())
                ? segment.getLotNo() : detail.getLotNo()));
        line.setIqcRequired(false);
        line.setUnitCost(nz(segment.getUnitCost()));
        return line;
    }

    private InventoryBalance requireBalance(Long warehouseSiteId, OsMaterialReturnDetail detail,
            Material materialMaster)
    {
        InventoryBalance balance = allocationService.lockBalance(detail.getMaterialId(), warehouseSiteId,
                detail.getZoneSiteId(), detail.getLocationSiteId(),
                resolveLotNo(materialMaster, detail.getLotNo()),
                STOCK_AVAILABLE);
        if (balance == null)
        {
            throw new ServiceException("OS_RETURN_STOCK_NOT_FOUND: 第 " + detail.getLineNo() + " 行物料["
                    + detail.getMaterialCode() + "]在所选仓库/库位/批次下无可用库存");
        }
        if (nz(balance.getAvailableQty()).compareTo(nz(detail.getQty())) < 0)
        {
            throw new ServiceException("OS_RETURN_STOCK_SHORT: 第 " + detail.getLineNo() + " 行物料["
                    + detail.getMaterialCode() + "]可用库存 " + nz(balance.getAvailableQty()).toPlainString()
                    + " 小于本次补发 " + nz(detail.getQty()).toPlainString());
        }
        return balance;
    }

    private void checkPostingResult(int written, int expected, String action)
    {
        if (written == 0)
        {
            throw new ServiceException("OS_RETURN_POSTING_REPLAY: 退补料" + action
                    + "流水已存在（可能上次确认中断），请核对单据状态后再操作");
        }
        if (written != expected)
        {
            throw new ServiceException("OS_RETURN_POSTING_PARTIAL: 退补料" + action + "流水仅写入 " + written
                    + "/" + expected + " 行，请检查库存流水完整性");
        }
    }

    private void updateDetails(List<OsMaterialReturnDetail> details, Map<Long, BigDecimal> unitCostByDetail,
            Map<Long, Long> txnByDetail, String operator)
    {
        for (OsMaterialReturnDetail detail : details)
        {
            OsMaterialReturnDetail update = new OsMaterialReturnDetail();
            update.setId(detail.getId());
            BigDecimal unitCost = unitCostByDetail.get(detail.getId());
            if (unitCost != null)
            {
                update.setUnitCost(unitCost);
            }
            Long txnId = txnByDetail.get(detail.getId());
            if (txnId != null)
            {
                update.setOutsideTxnId(txnId);
            }
            update.setUpdateBy(operator);
            returnDetailMapper.updateById(update);
        }
    }

    private Long resolveWarehouse(Long requested, String returnType, OsOrder order)
    {
        if (requested != null)
        {
            return requested;
        }
        if (TYPE_REMAIN_RETURN.equals(returnType))
        {
            return order.getInWarehouseId();
        }
        return latestIssueOutWarehouse(order.getId());
    }

    private Long latestIssueOutWarehouse(Long orderId)
    {
        List<OsMaterialIssue> issues = issueMapper.selectList(new LambdaQueryWrapper<OsMaterialIssue>()
                .eq(OsMaterialIssue::getOrderId, orderId)
                .eq(OsMaterialIssue::getIssueStatus, ISSUE_CONFIRMED)
                .orderByDesc(OsMaterialIssue::getId)
                .last("limit 1"));
        return issues == null || issues.isEmpty() ? null : issues.get(0).getOutWarehouseId();
    }

    private Long requireWarehouse(OsMaterialReturn materialReturn)
    {
        if (materialReturn.getWarehouseId() == null)
        {
            throw new ServiceException("OS_RETURN_WAREHOUSE_REQUIRED: 退补料单未指定本厂仓，且无法从订单/发料单推导");
        }
        return materialReturn.getWarehouseId();
    }

    private Long requireLedgerWarehouse(OsOrder order)
    {
        Long issueWarehouseId = latestIssueOutWarehouse(order.getId());
        if (issueWarehouseId == null)
        {
            throw new ServiceException("OS_RETURN_ISSUE_REQUIRED: 订单无已确认发料单，无法定位外协台账桶");
        }
        return issueWarehouseId;
    }

    private void validateWarehouse(Long warehouseId)
    {
        if (warehouseId == null)
        {
            throw new ServiceException("OS_RETURN_WAREHOUSE_REQUIRED: 本厂仓不能为空，且无法从订单/发料单推导");
        }
        Site site = siteMapper.selectById(warehouseId);
        if (site == null)
        {
            throw new ServiceException("OS_RETURN_WAREHOUSE_INVALID: 本厂仓不存在或已删除");
        }
        if (!SITE_WAREHOUSE.equals(site.getPrimaryUsage()))
        {
            throw new ServiceException("OS_RETURN_WAREHOUSE_INVALID: 本厂仓必须是用途为 WAREHOUSE 的地点");
        }
    }

    private void ensureRemaining(Map<Long, BigDecimal> remaining, OsOrderMaterial material, BigDecimal qty,
            int lineNo, String label)
    {
        BigDecimal left = nz(remaining.get(material.getId()));
        if (qty.compareTo(left) > 0)
        {
            throw new ServiceException("OS_RETURN_QTY_EXCEED: 第 " + lineNo + " 行" + label
                    + qty.toPlainString() + " 超过上限 " + left.toPlainString());
        }
        remaining.put(material.getId(), left.subtract(qty));
    }

    private LocalDate bizDateOf(OsMaterialReturn materialReturn)
    {
        return materialReturn.getReturnDate() == null ? LocalDate.now() : materialReturn.getReturnDate();
    }

    private Map<Long, OsOrderMaterial> loadMaterials(Long orderId)
    {
        List<OsOrderMaterial> materials = orderMaterialMapper.selectList(new LambdaQueryWrapper<OsOrderMaterial>()
                .eq(OsOrderMaterial::getOrderId, orderId)
                .orderByAsc(OsOrderMaterial::getLineNo));
        Map<Long, OsOrderMaterial> byId = new LinkedHashMap<>();
        for (OsOrderMaterial material : materials)
        {
            byId.put(material.getId(), material);
        }
        return byId;
    }

    private Map<Long, OsOrderDetail> loadOrderDetails(Long orderId)
    {
        List<OsOrderDetail> details = orderDetailMapper.selectList(new LambdaQueryWrapper<OsOrderDetail>()
                .eq(OsOrderDetail::getOrderId, orderId)
                .orderByAsc(OsOrderDetail::getLineNo));
        Map<Long, OsOrderDetail> byId = new LinkedHashMap<>();
        for (OsOrderDetail detail : details)
        {
            byId.put(detail.getId(), detail);
        }
        return byId;
    }

    private List<OsMaterialReturnDetail> selectDetails(Long returnId)
    {
        return returnDetailMapper.selectList(new LambdaQueryWrapper<OsMaterialReturnDetail>()
                .eq(OsMaterialReturnDetail::getReturnId, returnId)
                .orderByAsc(OsMaterialReturnDetail::getLineNo));
    }

    private void deleteDetails(Long returnId)
    {
        returnDetailMapper.delete(new LambdaQueryWrapper<OsMaterialReturnDetail>()
                .eq(OsMaterialReturnDetail::getReturnId, returnId));
    }

    private OsMaterialReturn requireReturn(Long id)
    {
        OsMaterialReturn materialReturn = id == null ? null : returnMapper.selectById(id);
        if (materialReturn == null)
        {
            throw new ServiceException("OS_RETURN_NOT_FOUND: 退补料单不存在");
        }
        return materialReturn;
    }

    private OsMaterialReturn lockReturn(Long id)
    {
        OsMaterialReturn materialReturn = id == null ? null : returnMapper.selectByIdForUpdate(id);
        if (materialReturn == null)
        {
            throw new ServiceException("OS_RETURN_NOT_FOUND: 退补料单不存在");
        }
        return materialReturn;
    }

    private OsOrder lockOrder(Long orderId)
    {
        OsOrder order = orderId == null ? null : orderMapper.selectByIdForUpdate(orderId);
        if (order == null)
        {
            throw new ServiceException("OS_RETURN_ORDER_NOT_FOUND: 委外订单不存在");
        }
        return order;
    }

    private void requireOrderStatus(OsOrder order)
    {
        String status = order.getOrderStatus();
        if (!OutsourceOrderRules.STATUS_APPROVED.equals(status)
                && !OutsourceOrderRules.STATUS_IN_PROGRESS.equals(status)
                && !OutsourceOrderRules.STATUS_COMPLETED.equals(status))
        {
            throw new ServiceException("OS_RETURN_ORDER_STATUS_INVALID: 仅已审核/执行中/已完成的订单允许退补料");
        }
    }

    private static BigDecimal nz(BigDecimal value)
    {
        return value == null ? ZERO : value;
    }

    private Map<Long, Material> loadReturnMaterials(List<OsMaterialReturnDetail> details)
    {
        Set<Long> materialIds = new LinkedHashSet<>();
        for (OsMaterialReturnDetail detail : details)
        {
            if (detail.getMaterialId() != null)
            {
                materialIds.add(detail.getMaterialId());
            }
        }
        return materialInfoFiller.loadMaterials(materialIds);
    }

    private static String resolveLotNo(Material material, String lotNo)
    {
        return material != null && "1".equals(material.getIsBatch()) ? normalizeLotNo(lotNo) : "";
    }

    private static String normalizeLotNo(String lotNo)
    {
        return StringUtils.hasText(lotNo) ? lotNo.trim() : "";
    }

    private static LocalDate toLocalDate(Date date)
    {
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private static Date toDateSafely(Object value)
    {
        if (value == null)
        {
            return null;
        }
        if (value instanceof Date)
        {
            return (Date) value;
        }
        return DateUtils.parseDate(value);
    }
}
