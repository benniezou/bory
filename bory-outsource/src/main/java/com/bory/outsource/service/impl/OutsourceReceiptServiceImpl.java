package com.bory.outsource.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.dto.InboundCommand;
import com.bory.inventory.domain.dto.InboundLine;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderDetail;
import com.bory.outsource.domain.OsOrderOperation;
import com.bory.outsource.domain.OsQcRecord;
import com.bory.outsource.domain.OsReceipt;
import com.bory.outsource.domain.OsReceiptDetail;
import com.bory.outsource.domain.dto.OsQcJudgeDTO;
import com.bory.outsource.domain.dto.OsReceiptLineDTO;
import com.bory.outsource.domain.dto.OsReceiptSaveDTO;
import com.bory.outsource.domain.support.OutsourceOrderRules;
import com.bory.outsource.domain.vo.OsReceiptDetailVO;
import com.bory.outsource.mapper.OsOrderDetailMapper;
import com.bory.outsource.mapper.OsOrderMapper;
import com.bory.outsource.mapper.OsOrderOperationMapper;
import com.bory.outsource.mapper.OsQcRecordMapper;
import com.bory.outsource.mapper.OsReceiptDetailMapper;
import com.bory.outsource.mapper.OsReceiptMapper;
import com.bory.outsource.service.IOutsourceOrderService;
import com.bory.outsource.service.IOutsourceReceiptService;
import com.bory.outsource.service.SubcontractPassProcessor;
import com.bory.qc.domain.QcBaseline;
import com.bory.qc.service.IQcBaselineService;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 委外收货服务实现。
 * <p>草稿只落单据；确认收货在同一事务内完成：一次入库过账（需检 IQC_PENDING / 免检 AVAILABLE）
 * → 逐行建质检记录 → 免检行委托统一放行处理器 → 订单行累计收货 → 单据确认与状态刷新。
 * 质检记录与收货明细一一对应（uk_os_qc_receipt_detail 兜底并发重复确认）。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class OutsourceReceiptServiceImpl implements IOutsourceReceiptService
{
    private static final String RULE_RECEIPT = "OUTSOURCE_RECEIPT";

    private static final String DOC_DRAFT = "DRAFT";

    private static final String DOC_CONFIRMED = "CONFIRMED";

    private static final String QC_REQUIRED_YES = "1";

    private static final String QC_REQUIRED_NO = "0";

    private static final String QC_RESULT_PENDING = "PENDING";

    private static final String QC_RESULT_NOT_REQUIRED = "NOT_REQUIRED";

    private static final String DUTY_COMPANY = "COMPANY";

    private static final String BACKFLUSH_PENDING = "PENDING";

    private static final String STOCK_IQC_PENDING = "IQC_PENDING";

    private static final String STOCK_AVAILABLE = "AVAILABLE";

    private static final String SITE_ZONE = "ZONE";

    private static final String DOC_TYPE_OUTSOURCE_RECEIPT = "OUTSOURCE_RECEIPT";

    private static final String BIZ_RECEIPT = "OUTSOURCE_RECEIPT";

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    @Autowired
    private OsReceiptMapper receiptMapper;

    @Autowired
    private OsReceiptDetailMapper receiptDetailMapper;

    @Autowired
    private OsOrderMapper orderMapper;

    @Autowired
    private OsOrderDetailMapper orderDetailMapper;

    @Autowired
    private OsOrderOperationMapper orderOperationMapper;

    @Autowired
    private OsQcRecordMapper qcRecordMapper;

    @Autowired
    private InventoryBalanceMapper balanceMapper;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private IInventoryPostingService postingService;

    @Autowired
    private IQcBaselineService qcBaselineService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private SubcontractPassProcessor subcontractPassProcessor;

    @Autowired
    private IOutsourceOrderService orderService;

    @Override
    public IPage<OsReceipt> selectReceiptPage(Page<OsReceipt> page, OsReceipt query)
    {
        OsReceipt q = query == null ? new OsReceipt() : query;
        LambdaQueryWrapper<OsReceipt> wrapper = new LambdaQueryWrapper<OsReceipt>()
                .eq(q.getOrderId() != null, OsReceipt::getOrderId, q.getOrderId())
                .eq(StringUtils.hasText(q.getReceiptStatus()), OsReceipt::getReceiptStatus, q.getReceiptStatus());
        if (StringUtils.hasText(q.getReceiptNo()))
        {
            wrapper.like(OsReceipt::getReceiptNo, q.getReceiptNo().trim());
        }
        Map<String, Object> params = q.getParams();
        Date begin = toDateSafely(params.get("beginTime"));
        Date end = toDateSafely(params.get("endTime"));
        if (begin != null)
        {
            wrapper.ge(OsReceipt::getReceiptDate, toLocalDate(begin));
        }
        if (end != null)
        {
            wrapper.lt(OsReceipt::getReceiptDate, toLocalDate(end).plusDays(1));
        }
        wrapper.orderByDesc(OsReceipt::getGmtCreate).orderByDesc(OsReceipt::getId);
        return receiptMapper.selectPage(page, wrapper);
    }

    @Override
    public OsReceiptDetailVO selectReceiptDetail(Long id)
    {
        OsReceipt receipt = requireReceipt(id);
        OsReceiptDetailVO vo = new OsReceiptDetailVO();
        vo.setReceipt(receipt);
        vo.setDetails(selectDetails(id));
        vo.setQcRecords(qcRecordMapper.selectList(new LambdaQueryWrapper<OsQcRecord>()
                .eq(OsQcRecord::getReceiptId, id)
                .orderByAsc(OsQcRecord::getReceiptDetailId)));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveReceipt(OsReceiptSaveDTO dto, String operator)
    {
        if (dto == null)
        {
            throw new ServiceException("OS_RECEIPT_SAVE_REQUIRED: 收货单保存参数不能为空");
        }
        if (dto.getLines() == null || dto.getLines().isEmpty())
        {
            throw new ServiceException("OS_RECEIPT_DETAIL_REQUIRED: 收货单明细不能为空");
        }
        OsReceipt receipt;
        OsOrder order;
        boolean create = dto.getId() == null;
        if (create)
        {
            if (dto.getOrderId() == null)
            {
                throw new ServiceException("OS_RECEIPT_ORDER_REQUIRED: 委外订单不能为空");
            }
            order = lockOrder(dto.getOrderId());
            requireOrderStatus(order);
            requireInWarehouse(order);
            receipt = new OsReceipt();
            receipt.setReceiptNo(businessCodeService.generate(RULE_RECEIPT));
            receipt.setOrderId(order.getId());
            receipt.setSupplierId(order.getSupplierId());
            receipt.setWarehouseId(order.getInWarehouseId());
            receipt.setReceiptStatus(DOC_DRAFT);
            receipt.setCreateBy(operator);
        }
        else
        {
            receipt = lockReceipt(dto.getId());
            if (!DOC_DRAFT.equals(receipt.getReceiptStatus()))
            {
                throw new ServiceException("OS_RECEIPT_CONFIRMED_LOCK: 已确认的收货单不允许修改");
            }
            if (dto.getOrderId() != null && !dto.getOrderId().equals(receipt.getOrderId()))
            {
                throw new ServiceException("OS_RECEIPT_ORDER_IMMUTABLE: 收货单所属订单不允许变更");
            }
            order = lockOrder(receipt.getOrderId());
            requireOrderStatus(order);
            requireInWarehouse(order);
            receipt.setSupplierId(order.getSupplierId());
            receipt.setWarehouseId(order.getInWarehouseId());
        }
        receipt.setReceiptDate(dto.getReceiptDate() == null ? LocalDate.now() : dto.getReceiptDate());
        receipt.setRemark(dto.getRemark());
        receipt.setUpdateBy(operator);

        Map<Long, OsOrderDetail> detailById = loadOrderDetails(order.getId());
        List<OsReceiptDetail> details = buildDetails(dto.getLines(), detailById);

        if (create)
        {
            receiptMapper.insert(receipt);
        }
        else
        {
            receiptMapper.updateById(receipt);
            deleteDetails(receipt.getId());
        }
        for (OsReceiptDetail detail : details)
        {
            detail.setReceiptId(receipt.getId());
            receiptDetailMapper.insert(detail);
        }
        return receipt.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeReceipt(Long id, String operator)
    {
        OsReceipt receipt = lockReceipt(id);
        if (!DOC_DRAFT.equals(receipt.getReceiptStatus()))
        {
            throw new ServiceException("OS_RECEIPT_CONFIRMED_LOCK: 仅草稿收货单允许删除");
        }
        deleteDetails(id);
        receiptMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmReceipt(Long id, String operator)
    {
        OsReceipt receipt = lockReceipt(id);
        if (DOC_CONFIRMED.equals(receipt.getReceiptStatus()))
        {
            throw new ServiceException("OS_RECEIPT_CONFIRMED_LOCK: 收货单已确认，不允许重复操作");
        }
        if (!DOC_DRAFT.equals(receipt.getReceiptStatus()))
        {
            throw new ServiceException("OS_RECEIPT_STATUS_INVALID: 仅草稿收货单允许确认");
        }
        List<OsReceiptDetail> details = selectDetails(id);
        if (details.isEmpty())
        {
            throw new ServiceException("OS_RECEIPT_DETAIL_REQUIRED: 收货单明细不能为空");
        }
        OsOrder order = lockOrder(receipt.getOrderId());
        requireOrderStatus(order);
        requireInWarehouse(order);
        Map<Long, OsOrderDetail> orderDetailById = loadOrderDetails(order.getId());

        Map<Long, BigDecimal> incomingByDetail = new HashMap<>();
        List<Long> materialIds = new ArrayList<>();
        for (OsReceiptDetail detail : details)
        {
            OsOrderDetail orderDetail = orderDetailById.get(detail.getOrderDetailId());
            if (orderDetail == null)
            {
                throw new ServiceException("OS_RECEIPT_DETAIL_INVALID: 第 " + detail.getLineNo()
                        + " 行订单明细不存在或不属于该订单");
            }
            if (nz(detail.getQty()).signum() <= 0)
            {
                throw new ServiceException("OS_RECEIPT_QTY_INVALID: 第 " + detail.getLineNo() + " 行收货数量必须大于 0");
            }
            incomingByDetail.merge(orderDetail.getId(), nz(detail.getQty()), BigDecimal::add);
            if (!materialIds.contains(detail.getMaterialId()))
            {
                materialIds.add(detail.getMaterialId());
            }
        }
        for (Map.Entry<Long, BigDecimal> entry : incomingByDetail.entrySet())
        {
            OsOrderDetail orderDetail = orderDetailById.get(entry.getKey());
            BigDecimal after = nz(orderDetail.getReceivedQty()).add(entry.getValue());
            if (after.compareTo(nz(orderDetail.getPlanQty())) > 0)
            {
                throw new ServiceException("OS_RECEIPT_QTY_EXCEED: 订单行[" + orderDetail.getLineNo()
                        + "]累计收货 " + after.toPlainString() + " 超过计划 " + nz(orderDetail.getPlanQty()).toPlainString());
            }
        }

        Map<Long, QcBaseline> baselines = qcBaselineService.resolveIqcBaselines(materialIds, order.getSupplierId());
        Map<Long, Site> siteCache = new HashMap<>();
        InboundCommand inbound = buildInboundCommand(receipt, order, details, baselines, siteCache, operator);
        int written = postingService.postInbound(inbound);
        if (written == 0)
        {
            throw new ServiceException("OS_RECEIPT_POSTING_REPLAY: 收货入库流水已存在（可能上次确认中断），请核对单据状态后再操作");
        }
        if (written != details.size())
        {
            throw new ServiceException("OS_RECEIPT_POSTING_PARTIAL: 收货入库流水仅写入 " + written + "/"
                    + details.size() + " 行，请检查库存流水完整性");
        }

        List<OsQcRecord> pendingReleases = new ArrayList<>();
        Map<Long, OsQcJudgeDTO> releaseDtos = new HashMap<>();
        for (OsReceiptDetail detail : details)
        {
            boolean required = baselines.containsKey(detail.getMaterialId());
            QcBaseline baseline = baselines.get(detail.getMaterialId());
            String lotNo = normalizeLotNo(detail.getLotNo());
            String stockStatus = required ? STOCK_IQC_PENDING : STOCK_AVAILABLE;
            InventoryBalance balance = findBalance(detail, order.getInWarehouseId(), lotNo, stockStatus);
            if (balance == null)
            {
                throw new ServiceException("OS_RECEIPT_BALANCE_NOT_FOUND: 第 " + detail.getLineNo()
                        + " 行物料[" + detail.getMaterialCode() + "]已过账但未找到" + stockStatus + "余额行");
            }
            OsQcRecord record = buildQcRecord(receipt, detail, order.getId(), required, baseline, operator);
            qcRecordMapper.insert(record);

            OsReceiptDetail detailUpdate = new OsReceiptDetail();
            detailUpdate.setId(detail.getId());
            detailUpdate.setQcRequired(required ? QC_REQUIRED_YES : QC_REQUIRED_NO);
            detailUpdate.setQcRecordId(record.getId());
            detailUpdate.setUpdateBy(operator);
            receiptDetailMapper.updateById(detailUpdate);
            if (!required)
            {
                pendingReleases.add(record);
                releaseDtos.put(record.getId(), buildAutoReleaseDto(detail));
            }
        }

        for (Map.Entry<Long, BigDecimal> entry : incomingByDetail.entrySet())
        {
            OsOrderDetail orderDetail = orderDetailById.get(entry.getKey());
            OsOrderDetail update = new OsOrderDetail();
            update.setId(orderDetail.getId());
            update.setReceivedQty(nz(orderDetail.getReceivedQty()).add(entry.getValue()));
            update.setUpdateBy(operator);
            orderDetailMapper.updateById(update);
        }
        if (OutsourceOrderRules.STATUS_APPROVED.equals(order.getOrderStatus()))
        {
            OsOrder update = new OsOrder();
            update.setId(order.getId());
            update.setOrderStatus(OutsourceOrderRules.STATUS_IN_PROGRESS);
            update.setUpdateBy(operator);
            orderMapper.updateById(update);
        }
        for (OsQcRecord record : pendingReleases)
        {
            subcontractPassProcessor.release(record, releaseDtos.get(record.getId()), operator);
        }

        OsReceipt update = new OsReceipt();
        update.setId(receipt.getId());
        update.setReceiptStatus(DOC_CONFIRMED);
        update.setConfirmedBy(operator);
        update.setConfirmedTime(new Date());
        update.setUpdateBy(operator);
        receiptMapper.updateById(update);
        orderService.refreshOrderStatus(order.getId(), operator);
    }

    private InboundCommand buildInboundCommand(OsReceipt receipt, OsOrder order, List<OsReceiptDetail> details,
            Map<Long, QcBaseline> baselines, Map<Long, Site> siteCache, String operator)
    {
        InboundCommand command = new InboundCommand();
        command.setDocType(DOC_TYPE_OUTSOURCE_RECEIPT);
        command.setDocId(receipt.getId());
        command.setDocNo(receipt.getReceiptNo());
        command.setBizType(BIZ_RECEIPT);
        command.setSourceDocNo(order.getOrderNo());
        command.setSupplierId(order.getSupplierId());
        command.setWarehouseSiteId(order.getInWarehouseId());
        command.setBizDate(receipt.getReceiptDate() == null ? LocalDate.now() : receipt.getReceiptDate());
        command.setOperator(operator);
        List<InboundLine> lines = new ArrayList<>(details.size());
        for (OsReceiptDetail detail : details)
        {
            Site location = siteMapper.selectById(detail.getLocationSiteId());
            if (location == null || location.getParentId() == null)
            {
                throw new ServiceException("OS_RECEIPT_LOCATION_REQUIRED: 第 " + detail.getLineNo()
                        + " 行收货库位不存在或未挂接库区");
            }
            Long zoneSiteId = location.getParentId();
            Site zone = siteCache.computeIfAbsent(zoneSiteId, siteMapper::selectById);
            if (zone == null || !SITE_ZONE.equals(zone.getPrimaryUsage()))
            {
                throw new ServiceException("OS_RECEIPT_ZONE_INVALID: 第 " + detail.getLineNo()
                        + " 行收货库位的上级地点不是用途为 ZONE 的库区");
            }
            InboundLine line = new InboundLine();
            line.setLineNo(detail.getLineNo());
            line.setDocLineId(detail.getId());
            line.setMaterialId(detail.getMaterialId());
            line.setMaterialCode(detail.getMaterialCode());
            line.setMaterialName(detail.getMaterialName());
            line.setSpecModel(detail.getSpecModel());
            line.setBaseUnitId(detail.getUnitId());
            line.setBaseUom(detail.getUnitName());
            line.setQty(nz(detail.getQty()));
            line.setZoneSiteId(zoneSiteId);
            line.setLocationSiteId(detail.getLocationSiteId());
            line.setLotNo(normalizeLotNo(detail.getLotNo()));
            line.setIqcRequired(baselines.containsKey(detail.getMaterialId()));
            line.setUnitCost(ZERO);
            lines.add(line);
        }
        command.setLines(lines);
        return command;
    }

    private OsQcRecord buildQcRecord(OsReceipt receipt, OsReceiptDetail detail, Long orderId, boolean required,
            QcBaseline baseline, String operator)
    {
        OsQcRecord record = new OsQcRecord();
        record.setQcNo(receipt.getReceiptNo() + "-QC" + detail.getLineNo());
        record.setReceiptId(receipt.getId());
        record.setReceiptDetailId(detail.getId());
        record.setOrderId(orderId);
        record.setOrderDetailId(detail.getOrderDetailId());
        record.setBaselineId(baseline == null ? null : baseline.getId());
        record.setMaterialId(detail.getMaterialId());
        record.setMaterialCode(detail.getMaterialCode());
        record.setMaterialName(detail.getMaterialName());
        record.setInspectionQty(nz(detail.getQty()));
        record.setQualifiedQty(ZERO);
        record.setRejectedQty(ZERO);
        record.setScrapQty(ZERO);
        record.setQcResult(required ? QC_RESULT_PENDING : QC_RESULT_NOT_REQUIRED);
        record.setCreateBy(operator);
        record.setUpdateBy(operator);
        return record;
    }

    private OsQcJudgeDTO buildAutoReleaseDto(OsReceiptDetail detail)
    {
        OsQcJudgeDTO dto = new OsQcJudgeDTO();
        dto.setQualifiedQty(nz(detail.getQty()));
        dto.setRejectedQty(ZERO);
        dto.setScrapQty(ZERO);
        dto.setDutyParty(DUTY_COMPANY);
        return dto;
    }

    private InventoryBalance findBalance(OsReceiptDetail detail, Long warehouseSiteId, String lotNo, String stockStatus)
    {
        List<InventoryBalance> rows = balanceMapper.selectList(new LambdaQueryWrapper<InventoryBalance>()
                .eq(InventoryBalance::getMaterialId, detail.getMaterialId())
                .eq(InventoryBalance::getWarehouseSiteId, warehouseSiteId)
                .eq(InventoryBalance::getLocationSiteId, detail.getLocationSiteId())
                .eq(InventoryBalance::getLotNo, lotNo)
                .eq(InventoryBalance::getStockStatus, stockStatus)
                .orderByDesc(InventoryBalance::getId));
        return rows == null || rows.isEmpty() ? null : rows.get(0);
    }

    private List<OsReceiptDetail> buildDetails(List<OsReceiptLineDTO> lines, Map<Long, OsOrderDetail> detailById)
    {
        List<OsReceiptDetail> details = new ArrayList<>(lines.size());
        Set<Integer> usedLineNos = new HashSet<>();
        int index = 1;
        for (OsReceiptLineDTO line : lines)
        {
            if (line == null)
            {
                throw new ServiceException("OS_RECEIPT_DETAIL_INVALID: 第 " + index + " 行明细为空");
            }
            OsOrderDetail orderDetail = line.getOrderDetailId() == null
                    ? null : detailById.get(line.getOrderDetailId());
            if (orderDetail == null)
            {
                throw new ServiceException("OS_RECEIPT_DETAIL_INVALID: 第 " + index
                        + " 行订单明细不存在或不属于该订单");
            }
            if (nz(line.getQty()).signum() <= 0)
            {
                throw new ServiceException("OS_RECEIPT_QTY_INVALID: 第 " + index + " 行收货数量必须大于 0");
            }
            if (line.getLocationSiteId() == null)
            {
                throw new ServiceException("OS_RECEIPT_LOCATION_REQUIRED: 第 " + index + " 行收货库位不能为空");
            }
            if (line.getOrderOperationId() != null)
            {
                OsOrderOperation operation = orderOperationMapper.selectById(line.getOrderOperationId());
                if (operation == null || !orderDetail.getId().equals(operation.getOrderDetailId()))
                {
                    throw new ServiceException("OS_RECEIPT_OPERATION_INVALID: 第 " + index
                            + " 行工序不存在或不属于该订单明细");
                }
            }
            int lineNo = line.getLineNo() == null ? index : line.getLineNo();
            if (!usedLineNos.add(lineNo))
            {
                throw new ServiceException("OS_RECEIPT_LINE_NO_DUP: 收货明细行号重复：" + lineNo);
            }
            OsReceiptDetail detail = new OsReceiptDetail();
            detail.setLineNo(lineNo);
            detail.setOrderDetailId(orderDetail.getId());
            detail.setOrderOperationId(line.getOrderOperationId());
            detail.setMaterialId(orderDetail.getMaterialId());
            detail.setMaterialCode(orderDetail.getMaterialCode());
            detail.setMaterialName(orderDetail.getMaterialName());
            detail.setSpecModel(orderDetail.getSpecModel());
            detail.setUnitId(orderDetail.getUnitId());
            detail.setUnitName(orderDetail.getUnitName());
            detail.setQty(nz(line.getQty()));
            detail.setQualifiedQty(ZERO);
            detail.setRejectedQty(ZERO);
            detail.setScrapQty(ZERO);
            detail.setLotNo(normalizeLotNo(line.getLotNo()));
            detail.setLocationSiteId(line.getLocationSiteId());
            detail.setBackflushStatus(BACKFLUSH_PENDING);
            detail.setQcRequired(QC_REQUIRED_NO);
            details.add(detail);
            index++;
        }
        return details;
    }

    private Map<Long, OsOrderDetail> loadOrderDetails(Long orderId)
    {
        List<OsOrderDetail> details = orderDetailMapper.selectList(new LambdaQueryWrapper<OsOrderDetail>()
                .eq(OsOrderDetail::getOrderId, orderId)
                .orderByAsc(OsOrderDetail::getLineNo));
        Map<Long, OsOrderDetail> detailById = new HashMap<>();
        for (OsOrderDetail detail : details)
        {
            detailById.put(detail.getId(), detail);
        }
        return detailById;
    }

    private List<OsReceiptDetail> selectDetails(Long receiptId)
    {
        return receiptDetailMapper.selectList(new LambdaQueryWrapper<OsReceiptDetail>()
                .eq(OsReceiptDetail::getReceiptId, receiptId)
                .orderByAsc(OsReceiptDetail::getLineNo)
                .orderByAsc(OsReceiptDetail::getId));
    }

    private void deleteDetails(Long receiptId)
    {
        receiptDetailMapper.delete(new LambdaQueryWrapper<OsReceiptDetail>()
                .eq(OsReceiptDetail::getReceiptId, receiptId));
    }

    private void requireOrderStatus(OsOrder order)
    {
        String status = order.getOrderStatus();
        if (!OutsourceOrderRules.STATUS_APPROVED.equals(status)
                && !OutsourceOrderRules.STATUS_IN_PROGRESS.equals(status))
        {
            throw new ServiceException("OS_RECEIPT_ORDER_STATUS_INVALID: 仅已审核或执行中的订单允许收货");
        }
    }

    private void requireInWarehouse(OsOrder order)
    {
        if (order.getInWarehouseId() == null)
        {
            throw new ServiceException("OS_RECEIPT_WAREHOUSE_REQUIRED: 订单未指定收货仓，无法收货");
        }
    }

    private OsReceipt requireReceipt(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("OS_RECEIPT_ID_REQUIRED: 收货单ID不能为空");
        }
        OsReceipt receipt = receiptMapper.selectById(id);
        if (receipt == null)
        {
            throw new ServiceException("OS_RECEIPT_NOT_FOUND: 收货单不存在或已删除");
        }
        return receipt;
    }

    private OsReceipt lockReceipt(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("OS_RECEIPT_ID_REQUIRED: 收货单ID不能为空");
        }
        OsReceipt receipt = receiptMapper.selectByIdForUpdate(id);
        if (receipt == null)
        {
            throw new ServiceException("OS_RECEIPT_NOT_FOUND: 收货单不存在或已删除");
        }
        return receipt;
    }

    private OsOrder lockOrder(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("OS_RECEIPT_ORDER_REQUIRED: 委外订单不能为空");
        }
        OsOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null)
        {
            throw new ServiceException("OS_ORDER_NOT_FOUND: 订单不存在或已删除");
        }
        return order;
    }

    private static String normalizeLotNo(String lotNo)
    {
        return StringUtils.hasText(lotNo) ? lotNo.trim() : "";
    }

    private static BigDecimal nz(BigDecimal value)
    {
        return value == null ? ZERO : value;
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
