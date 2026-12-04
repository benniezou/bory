package com.bory.outsource.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.outsource.domain.InvOutsideStock;
import com.bory.outsource.domain.OsAlertLog;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderChange;
import com.bory.outsource.domain.OsOrderDetail;
import com.bory.outsource.domain.OsOrderMaterial;
import com.bory.outsource.domain.OsOrderMold;
import com.bory.outsource.domain.OsOrderOperation;
import com.bory.outsource.domain.dto.OsOrderDetailSaveDTO;
import com.bory.outsource.domain.dto.OsOrderFromDemandDTO;
import com.bory.outsource.domain.dto.OsOrderMaterialSaveDTO;
import com.bory.outsource.domain.dto.OsOrderMoldSaveDTO;
import com.bory.outsource.domain.dto.OsOrderOperationSaveDTO;
import com.bory.outsource.domain.dto.OsOrderSaveDTO;
import com.bory.outsource.domain.support.CloseGateEvaluator;
import com.bory.outsource.domain.support.OutsourceOrderRules;
import com.bory.outsource.domain.vo.CloseCheckVO;
import com.bory.outsource.domain.vo.OsOrderDetailVO;
import com.bory.outsource.mapper.InvOutsideStockMapper;
import com.bory.outsource.mapper.OsAlertLogMapper;
import com.bory.outsource.mapper.OsCostRecordMapper;
import com.bory.outsource.mapper.OsMaterialIssueMapper;
import com.bory.outsource.mapper.OsMaterialReturnMapper;
import com.bory.outsource.mapper.OsMoldTransferMapper;
import com.bory.outsource.mapper.OsOrderChangeMapper;
import com.bory.outsource.mapper.OsOrderDetailMapper;
import com.bory.outsource.mapper.OsOrderMapper;
import com.bory.outsource.mapper.OsOrderMaterialMapper;
import com.bory.outsource.mapper.OsOrderMoldMapper;
import com.bory.outsource.mapper.OsOrderOperationMapper;
import com.bory.outsource.mapper.OsOutsideWarehouseMapper;
import com.bory.outsource.mapper.OsQcRecordMapper;
import com.bory.outsource.mapper.OsReceiptMapper;
import com.bory.outsource.service.IOutsourceOrderService;
import com.bory.outsource.domain.OsCostRecord;
import com.bory.outsource.domain.OsMaterialIssue;
import com.bory.outsource.domain.OsMaterialReturn;
import com.bory.outsource.domain.OsMoldTransfer;
import com.bory.outsource.domain.OsOutsideWarehouse;
import com.bory.outsource.domain.OsReceipt;
import com.bory.production.domain.MrpProductionSuggestion;
import com.bory.production.domain.ProductionOrder;
import com.bory.production.domain.ProductionOrderMaterial;
import com.bory.production.mapper.MrpProductionSuggestionMapper;
import com.bory.production.mapper.ProductionOrderMapper;
import com.bory.production.mapper.ProductionOrderMaterialMapper;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.supplier.domain.Supplier;
import com.bory.supplier.service.ISupplierService;
import com.bory.system.service.IBusinessCodeService;
import com.alibaba.fastjson2.JSON;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 委外订单服务实现。
 * <p>保存草稿整单重建：头在锁内更新，工序/用料/模具/明细物理删除后按前端行号重建，
 * 避免 uk_os_detail_line 等唯一键与历史草稿行冲突；金额一律由 {@link OutsourceOrderRules#recalc} 重算。</p>
 * <p>结案三清由 {@link CloseGateEvaluator} 统一判定（9 参），本类只负责查库取 6 个门禁布尔，不重复追加检查。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class OutsourceOrderServiceImpl implements IOutsourceOrderService
{
    private static final String RULE_ORDER = "OUTSOURCE_ORDER";

    private static final Set<String> ORDER_TYPES = Set.of("PROCESS", "PRODUCT", "MIXED");

    private static final Set<String> MODES = Set.of("PROCESS", "PRODUCT");

    private static final Set<String> SOURCE_TYPES = Set.of("PRODUCTION_ORDER", "MRP_SUGGESTION", "MANUAL");

    private static final String SOURCE_MANUAL = "MANUAL";

    private static final String MODE_PROCESS = "PROCESS";

    private static final String MODE_PRODUCT = "PRODUCT";

    private static final String SITE_WAREHOUSE = "WAREHOUSE";

    private static final String OUTSIDE_ENABLED = "ENABLED";

    private static final String SUPPLY_COMPANY = "COMPANY";

    private static final String SUPPLY_SUPPLIER = "SUPPLIER";

    private static final String MOLD_OWNER_COMPANY = "COMPANY";

    private static final String MOLD_AT_COMPANY = "AT_COMPANY";

    private static final String DOC_DRAFT = "DRAFT";

    private static final String DOC_CONFIRMED = "CONFIRMED";

    private static final String QC_PENDING = "PENDING";

    private static final String ALERT_OVER_LOSS = "OVER_LOSS";

    private static final String ALERT_HANDLED = "HANDLED";

    private static final String FEE_MATERIAL_DEDUCT = "MATERIAL_DEDUCT";

    private static final String TRANSFER_OUT = "OUT";

    private static final String LINE_PENDING = "PENDING";

    private static final String LINE_ISSUED = "ISSUED";

    private static final String LINE_PARTIAL_RECEIVED = "PARTIAL_RECEIVED";

    private static final String LINE_COMPLETED = "COMPLETED";

    private static final String LINE_CLOSED = "CLOSED";

    private static final String DEFAULT_CURRENCY = "CNY";

    private static final BigDecimal DEFAULT_TAX_RATE = new BigDecimal("0.13");

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    @Autowired
    private OsOrderMapper orderMapper;

    @Autowired
    private OsOrderDetailMapper detailMapper;

    @Autowired
    private OsOrderOperationMapper operationMapper;

    @Autowired
    private OsOrderMaterialMapper materialMapper;

    @Autowired
    private OsOrderMoldMapper orderMoldMapper;

    @Autowired
    private OsOrderChangeMapper changeMapper;

    @Autowired
    private OsMaterialIssueMapper issueMapper;

    @Autowired
    private OsReceiptMapper receiptMapper;

    @Autowired
    private OsMaterialReturnMapper returnMapper;

    @Autowired
    private OsQcRecordMapper qcRecordMapper;

    @Autowired
    private OsMoldTransferMapper moldTransferMapper;

    @Autowired
    private OsAlertLogMapper alertLogMapper;

    @Autowired
    private OsCostRecordMapper costRecordMapper;

    @Autowired
    private InvOutsideStockMapper outsideStockMapper;

    @Autowired
    private OsOutsideWarehouseMapper outsideWarehouseMapper;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private ProductionOrderMapper productionOrderMapper;

    @Autowired
    private ProductionOrderMaterialMapper productionOrderMaterialMapper;

    @Autowired
    private MrpProductionSuggestionMapper mrpSuggestionMapper;

    @Autowired
    private ISupplierService supplierService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<OsOrder> selectOrderPage(Page<OsOrder> page, OsOrder query)
    {
        OsOrder q = query == null ? new OsOrder() : query;
        LambdaQueryWrapper<OsOrder> wrapper = new LambdaQueryWrapper<OsOrder>()
                .eq(q.getSupplierId() != null, OsOrder::getSupplierId, q.getSupplierId())
                .eq(StringUtils.hasText(q.getOrderStatus()), OsOrder::getOrderStatus, q.getOrderStatus())
                .eq(StringUtils.hasText(q.getOrderType()), OsOrder::getOrderType, q.getOrderType())
                .eq(StringUtils.hasText(q.getSourceType()), OsOrder::getSourceType, q.getSourceType())
                .eq(q.getOutWarehouseId() != null, OsOrder::getOutWarehouseId, q.getOutWarehouseId());
        if (StringUtils.hasText(q.getOrderNo()))
        {
            String keyword = q.getOrderNo().trim();
            wrapper.and(w -> w.like(OsOrder::getOrderNo, keyword).or().like(OsOrder::getSourceRefNo, keyword));
        }
        Map<String, Object> params = q.getParams();
        Date begin = toDateSafely(params.get("beginTime"));
        Date end = toDateSafely(params.get("endTime"));
        if (begin != null)
        {
            wrapper.ge(OsOrder::getOrderDate, toLocalDate(begin));
        }
        if (end != null)
        {
            wrapper.lt(OsOrder::getOrderDate, toLocalDate(end).plusDays(1));
        }
        wrapper.orderByDesc(OsOrder::getGmtCreate).orderByDesc(OsOrder::getId);
        return orderMapper.selectPage(page, wrapper);
    }

    @Override
    public OsOrderDetailVO selectOrderDetail(Long id)
    {
        OsOrder order = requireOrder(id);
        List<OsOrderDetail> details = selectDetails(id);
        List<OsOrderOperation> operations = operationMapper.selectList(
                new LambdaQueryWrapper<OsOrderOperation>()
                        .eq(OsOrderOperation::getOrderId, id)
                        .orderByAsc(OsOrderOperation::getOrderDetailId)
                        .orderByAsc(OsOrderOperation::getOperationSeq));
        List<OsOrderMaterial> materials = selectMaterials(id);
        List<OsOrderMold> molds = orderMoldMapper.selectList(
                new LambdaQueryWrapper<OsOrderMold>()
                        .eq(OsOrderMold::getOrderId, id)
                        .orderByAsc(OsOrderMold::getId));
        List<OsOrderChange> changes = changeMapper.selectList(new LambdaQueryWrapper<OsOrderChange>()
                .eq(OsOrderChange::getOrderId, id)
                .orderByDesc(OsOrderChange::getGmtCreate)
                .orderByDesc(OsOrderChange::getId));

        OsOrderDetailVO vo = new OsOrderDetailVO();
        vo.setOrder(order);
        vo.setDetails(details);
        vo.setOperations(operations);
        vo.setMaterials(materials);
        vo.setMolds(molds);
        vo.setChanges(changes);
        vo.setIssueDocCount((int) count(issueMapper, new LambdaQueryWrapper<OsMaterialIssue>()
                .eq(OsMaterialIssue::getOrderId, id).eq(OsMaterialIssue::getIssueStatus, DOC_CONFIRMED)));
        vo.setReceiptDocCount((int) count(receiptMapper, new LambdaQueryWrapper<OsReceipt>()
                .eq(OsReceipt::getOrderId, id).eq(OsReceipt::getReceiptStatus, DOC_CONFIRMED)));
        vo.setPendingQcCount((int) count(qcRecordMapper, new LambdaQueryWrapper<com.bory.outsource.domain.OsQcRecord>()
                .eq(com.bory.outsource.domain.OsQcRecord::getOrderId, id)
                .eq(com.bory.outsource.domain.OsQcRecord::getQcResult, QC_PENDING)));
        vo.setTotalIssuedQty(sumCompanyIssued(materials));
        vo.setTotalReceivedQty(sumDetail(details, "received"));
        vo.setTotalQualifiedQty(sumDetail(details, "qualified"));
        vo.setTotalRejectedQty(sumDetail(details, "rejected"));
        vo.setTotalScrapQty(sumDetail(details, "scrap"));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveOrder(OsOrderSaveDTO dto, String operator)
    {
        validateSaveHead(dto);
        Supplier supplier = supplierService.selectSupplierById(dto.getSupplierId());
        if (supplier == null)
        {
            throw new ServiceException("OS_SUPPLIER_NOT_FOUND: 供应商不存在或已删除");
        }
        requireInWarehouse(dto.getInWarehouseId());
        requireOutsideWarehouse(dto.getOutWarehouseId(), dto.getSupplierId());

        OsOrder order;
        boolean create = dto.getId() == null;
        if (create)
        {
            order = new OsOrder();
            order.setOrderNo(businessCodeService.generate(RULE_ORDER));
            order.setOrderStatus(OutsourceOrderRules.STATUS_DRAFT);
            order.setCreateBy(operator);
        }
        else
        {
            order = lockOrder(dto.getId());
            OutsourceOrderRules.assertDraft(order);
        }
        fillHead(order, dto, supplier);
        order.setUpdateBy(operator);

        List<OsOrderDetail> details = buildDetails(dto.getDetails(), order);
        OutsourceOrderRules.recalc(order, details);

        if (create)
        {
            orderMapper.insert(order);
        }
        else
        {
            orderMapper.updateById(order);
            deleteChildRows(order.getId());
            // 明细走物理删：uk_os_detail_line(order_id, line_no) 与逻辑删行互斥（Ruling 9）
            detailMapper.deletePhysicallyByOrderId(order.getId());
        }
        for (int i = 0; i < details.size(); i++)
        {
            OsOrderDetail detail = details.get(i);
            OsOrderDetailSaveDTO lineDto = dto.getDetails().get(i);
            detail.setOrderId(order.getId());
            detailMapper.insert(detail);
            insertOperations(order.getId(), detail.getId(), lineDto, operator);
            insertMaterials(order.getId(), detail.getId(), detail.getPlanQty(), lineDto, operator);
            insertMolds(order.getId(), detail.getId(), lineDto, operator);
        }
        return order.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeOrder(Long id, String operator)
    {
        OsOrder order = lockOrder(id);
        OutsourceOrderRules.assertDraft(order);
        deleteChildRows(id);
        // 订单已逻辑删，行号不再复用：明细走逻辑删保留编辑痕迹（Ruling 9）
        detailMapper.delete(new LambdaQueryWrapper<OsOrderDetail>().eq(OsOrderDetail::getOrderId, id));
        orderMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createFromDemand(OsOrderFromDemandDTO dto, String operator)
    {
        if (dto == null || dto.getSourceId() == null || !StringUtils.hasText(dto.getSourceType()))
        {
            throw new ServiceException("OS_ORDER_SOURCE_REQUIRED: 来源类型与来源单据不能为空");
        }
        OsOrderSaveDTO save = new OsOrderSaveDTO();
        save.setSupplierId(dto.getSupplierId());
        save.setOutWarehouseId(dto.getOutWarehouseId());
        save.setInWarehouseId(dto.getInWarehouseId());
        save.setSourceType(dto.getSourceType());
        save.setOrderType(MODE_PRODUCT);
        save.setRemark(dto.getRemark());

        List<OsOrderDetailSaveDTO> lines = new ArrayList<>();
        if ("PRODUCTION_ORDER".equals(dto.getSourceType()))
        {
            ProductionOrder mo = productionOrderMapper.selectById(dto.getSourceId());
            if (mo == null)
            {
                throw new ServiceException("OS_SOURCE_NOT_FOUND: 生产工单不存在或已删除");
            }
            save.setSourceRefNo(mo.getMoNo());
            OsOrderDetailSaveDTO line = newline(1, mo.getProductId(), mo.getPlanQty());
            line.setWoId(mo.getId());
            line.setWoNo(mo.getMoNo());
            line.setBomId(mo.getBomId());
            line.setExpectedDate(dto.getExpectedDate() != null ? dto.getExpectedDate() : mo.getPlanEndDate());
            List<ProductionOrderMaterial> moMaterials = productionOrderMaterialMapper.selectList(
                    new LambdaQueryWrapper<ProductionOrderMaterial>()
                            .eq(ProductionOrderMaterial::getMoId, mo.getId())
                            .orderByAsc(ProductionOrderMaterial::getLineNo));
            List<OsOrderMaterialSaveDTO> materials = new ArrayList<>();
            int materialLine = 1;
            for (ProductionOrderMaterial moMaterial : moMaterials)
            {
                OsOrderMaterialSaveDTO materialDto = new OsOrderMaterialSaveDTO();
                materialDto.setLineNo(materialLine++);
                materialDto.setSupplyMode(SUPPLY_COMPANY.equals(moMaterial.getSupplyType())
                        ? SUPPLY_COMPANY : SUPPLY_SUPPLIER);
                materialDto.setMaterialId(moMaterial.getMaterialId());
                materialDto.setPerQty(nz(moMaterial.getUnitUsageQty()).signum() == 0
                        ? BigDecimal.ONE : moMaterial.getUnitUsageQty());
                materialDto.setLossRate(nz(moMaterial.getScrapRate()));
                materials.add(materialDto);
            }
            line.setMaterials(materials);
            lines.add(line);
        }
        else if ("MRP_SUGGESTION".equals(dto.getSourceType()))
        {
            MrpProductionSuggestion suggestion = mrpSuggestionMapper.selectById(dto.getSourceId());
            if (suggestion == null)
            {
                throw new ServiceException("OS_SOURCE_NOT_FOUND: MRP 生产建议不存在或已删除");
            }
            save.setSourceRefNo(suggestion.getSuggestionNo());
            OsOrderDetailSaveDTO line = newline(1, suggestion.getMaterialId(), suggestion.getSuggestedQty());
            line.setExpectedDate(dto.getExpectedDate() != null ? dto.getExpectedDate() : suggestion.getRequiredDate());
            lines.add(line);
        }
        else
        {
            throw new ServiceException("OS_ORDER_SOURCE_TYPE_INVALID: 来源类型只支持 PRODUCTION_ORDER / MRP_SUGGESTION");
        }
        save.setDetails(lines);
        return saveOrder(save, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveOrder(Long id, String operator)
    {
        OsOrder order = lockOrder(id);
        OutsourceOrderRules.assertApprovable(order);
        List<OsOrderDetail> details = selectDetails(id);
        if (details.isEmpty())
        {
            throw new ServiceException("OS_ORDER_DETAIL_REQUIRED: 订单明细不能为空");
        }
        OutsourceOrderRules.recalc(order, details);
        for (OsOrderDetail detail : details)
        {
            OsOrderDetail update = new OsOrderDetail();
            update.setId(detail.getId());
            update.setAmount(detail.getAmount());
            update.setUntaxedAmount(detail.getUntaxedAmount());
            update.setUpdateBy(operator);
            detailMapper.updateById(update);
        }
        OsOrder update = new OsOrder();
        update.setId(id);
        update.setOrderStatus(OutsourceOrderRules.STATUS_APPROVED);
        update.setAuditBy(operator);
        update.setAuditTime(new Date());
        update.setTotalAmount(order.getTotalAmount());
        update.setUntaxedAmount(order.getUntaxedAmount());
        update.setUpdateBy(operator);
        orderMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelOrder(Long id, String operator)
    {
        OsOrder order = lockOrder(id);
        long confirmed = count(issueMapper, new LambdaQueryWrapper<OsMaterialIssue>()
                .eq(OsMaterialIssue::getOrderId, id).eq(OsMaterialIssue::getIssueStatus, DOC_CONFIRMED))
                + count(receiptMapper, new LambdaQueryWrapper<OsReceipt>()
                .eq(OsReceipt::getOrderId, id).eq(OsReceipt::getReceiptStatus, DOC_CONFIRMED));
        OutsourceOrderRules.assertCancellable(order, confirmed > 0);
        OsOrder update = new OsOrder();
        update.setId(id);
        update.setOrderStatus(OutsourceOrderRules.STATUS_CANCELLED);
        update.setUpdateBy(operator);
        orderMapper.updateById(update);
    }

    @Override
    public CloseCheckVO checkClose(Long id)
    {
        OsOrder order = requireOrder(id);
        List<OsOrderDetail> details = selectDetails(id);
        List<OsOrderMaterial> materials = selectMaterials(id);
        List<OsOrderMold> molds = orderMoldMapper.selectList(new LambdaQueryWrapper<OsOrderMold>()
                .eq(OsOrderMold::getOrderId, id));

        boolean hasDraftDoc = count(issueMapper, new LambdaQueryWrapper<OsMaterialIssue>()
                .eq(OsMaterialIssue::getOrderId, id).eq(OsMaterialIssue::getIssueStatus, DOC_DRAFT))
                + count(receiptMapper, new LambdaQueryWrapper<OsReceipt>()
                .eq(OsReceipt::getOrderId, id).eq(OsReceipt::getReceiptStatus, DOC_DRAFT)) > 0;
        boolean hasPendingQc = count(qcRecordMapper, new LambdaQueryWrapper<com.bory.outsource.domain.OsQcRecord>()
                .eq(com.bory.outsource.domain.OsQcRecord::getOrderId, id)
                .eq(com.bory.outsource.domain.OsQcRecord::getQcResult, QC_PENDING)) > 0;
        boolean hasUnconfirmedReturn = count(returnMapper, new LambdaQueryWrapper<OsMaterialReturn>()
                .eq(OsMaterialReturn::getOrderId, id).eq(OsMaterialReturn::getReturnStatus, DOC_DRAFT)) > 0;
        boolean hasUnhandledOverLoss = hasUnhandledOverLoss(id);
        boolean hasNegativeOutsideStock = hasNegativeOutsideStock(order, materials);
        boolean hasOpenMoldTransfer = hasOpenMoldTransfer(id);

        return CloseGateEvaluator.evaluate(details, materials, molds, hasDraftDoc, hasPendingQc,
                hasUnconfirmedReturn, hasUnhandledOverLoss, hasNegativeOutsideStock, hasOpenMoldTransfer);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeOrder(Long id, String operator)
    {
        OsOrder order = lockOrder(id);
        OutsourceOrderRules.assertClosable(order);
        CloseCheckVO check = checkClose(id);
        if (!check.isPass())
        {
            throw new ServiceException("OS_ORDER_CLOSE_CHECK_FAILED: 三清未通过，请处理未通过项后重试")
                    .setDetailMessage(JSON.toJSONString(check));
        }
        OsOrder update = new OsOrder();
        update.setId(id);
        update.setOrderStatus(OutsourceOrderRules.STATUS_CLOSED);
        update.setCloseBy(operator);
        update.setCloseTime(new Date());
        update.setUpdateBy(operator);
        orderMapper.updateById(update);
        for (OsOrderDetail detail : selectDetails(id))
        {
            OsOrderDetail lineUpdate = new OsOrderDetail();
            lineUpdate.setId(detail.getId());
            lineUpdate.setLineStatus(LINE_CLOSED);
            lineUpdate.setUpdateBy(operator);
            detailMapper.updateById(lineUpdate);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void refreshOrderStatus(Long id, String operator)
    {
        if (id == null)
        {
            throw new ServiceException("OS_ORDER_ID_REQUIRED: 订单ID不能为空");
        }
        OsOrder order = lockOrder(id);
        String status = order.getOrderStatus();
        if (OutsourceOrderRules.STATUS_CLOSED.equals(status)
                || OutsourceOrderRules.STATUS_CANCELLED.equals(status)
                || OutsourceOrderRules.STATUS_DRAFT.equals(status))
        {
            return;
        }
        List<OsOrderDetail> details = selectDetails(id);
        if (details.isEmpty())
        {
            return;
        }
        boolean pendingQc = count(qcRecordMapper, new LambdaQueryWrapper<com.bory.outsource.domain.OsQcRecord>()
                .eq(com.bory.outsource.domain.OsQcRecord::getOrderId, id)
                .eq(com.bory.outsource.domain.OsQcRecord::getQcResult, QC_PENDING)) > 0;
        Map<Long, BigDecimal> issuedByDetail = new HashMap<>();
        for (OsOrderMaterial material : selectMaterials(id))
        {
            if (SUPPLY_COMPANY.equals(material.getSupplyMode()) && material.getOrderDetailId() != null)
            {
                issuedByDetail.merge(material.getOrderDetailId(), nz(material.getIssuedQty()), BigDecimal::add);
            }
        }
        boolean allReceived = true;
        for (OsOrderDetail detail : details)
        {
            BigDecimal received = nz(detail.getReceivedQty());
            BigDecimal planQty = nz(detail.getPlanQty());
            BigDecimal issued = issuedByDetail.getOrDefault(detail.getId(), ZERO);
            boolean lineDone = received.compareTo(planQty) >= 0;
            if (!lineDone)
            {
                allReceived = false;
            }
            String lineStatus = lineDone && !pendingQc ? LINE_COMPLETED
                    : received.signum() > 0 ? LINE_PARTIAL_RECEIVED
                    : issued.signum() > 0 ? LINE_ISSUED : LINE_PENDING;
            if (!lineStatus.equals(detail.getLineStatus()))
            {
                OsOrderDetail update = new OsOrderDetail();
                update.setId(detail.getId());
                update.setLineStatus(lineStatus);
                update.setUpdateBy(operator);
                detailMapper.updateById(update);
            }
        }
        String newStatus = allReceived && !pendingQc
                ? OutsourceOrderRules.STATUS_COMPLETED : OutsourceOrderRules.STATUS_IN_PROGRESS;
        if (!newStatus.equals(status))
        {
            OsOrder update = new OsOrder();
            update.setId(id);
            update.setOrderStatus(newStatus);
            update.setUpdateBy(operator);
            orderMapper.updateById(update);
        }
    }

    private void validateSaveHead(OsOrderSaveDTO dto)
    {
        if (dto == null)
        {
            throw new ServiceException("OS_ORDER_SAVE_REQUIRED: 订单保存参数不能为空");
        }
        if (dto.getSupplierId() == null)
        {
            throw new ServiceException("OS_ORDER_SUPPLIER_REQUIRED: 供应商不能为空");
        }
        if (dto.getOutWarehouseId() == null)
        {
            throw new ServiceException("OS_ORDER_OUT_WAREHOUSE_REQUIRED: 外协仓不能为空");
        }
        if (dto.getInWarehouseId() == null)
        {
            throw new ServiceException("OS_ORDER_IN_WAREHOUSE_REQUIRED: 收货仓不能为空");
        }
        if (dto.getDetails() == null || dto.getDetails().isEmpty())
        {
            throw new ServiceException("OS_ORDER_DETAIL_REQUIRED: 订单明细不能为空");
        }
    }

    private void fillHead(OsOrder order, OsOrderSaveDTO dto, Supplier supplier)
    {
        String sourceType = StringUtils.hasText(dto.getSourceType()) ? dto.getSourceType() : SOURCE_MANUAL;
        if (!SOURCE_TYPES.contains(sourceType))
        {
            throw new ServiceException("OS_ORDER_SOURCE_TYPE_INVALID: 来源类型只支持 PRODUCTION_ORDER / MRP_SUGGESTION / MANUAL");
        }
        String orderType = StringUtils.hasText(dto.getOrderType()) ? dto.getOrderType() : MODE_PROCESS;
        if (!ORDER_TYPES.contains(orderType))
        {
            throw new ServiceException("OS_ORDER_TYPE_INVALID: 订单类型只支持 PROCESS / PRODUCT / MIXED");
        }
        BigDecimal taxRate = dto.getTaxRate() == null ? DEFAULT_TAX_RATE : dto.getTaxRate();
        if (taxRate.signum() < 0)
        {
            throw new ServiceException("OS_ORDER_TAX_RATE_INVALID: 税率不能为负");
        }
        order.setSupplierId(dto.getSupplierId());
        order.setSupplierName(supplier.getSupplierName());
        order.setSourceType(sourceType);
        order.setSourceRefNo(dto.getSourceRefNo());
        order.setOrderType(orderType);
        order.setOutWarehouseId(dto.getOutWarehouseId());
        order.setInWarehouseId(dto.getInWarehouseId());
        order.setOrderDate(dto.getOrderDate() == null ? LocalDate.now() : dto.getOrderDate());
        order.setExpectedDate(dto.getExpectedDate());
        order.setCurrencyCode(StringUtils.hasText(dto.getCurrencyCode()) ? dto.getCurrencyCode() : DEFAULT_CURRENCY);
        order.setTaxRate(taxRate);
        order.setRemark(dto.getRemark());
    }

    private List<OsOrderDetail> buildDetails(List<OsOrderDetailSaveDTO> lines, OsOrder order)
    {
        List<OsOrderDetail> details = new ArrayList<>(lines.size());
        Set<Integer> usedLineNos = new HashSet<>();
        // 单位名不在 material 表内：base_unit_id 指向字典 erp_material_unit 的 dict_code，
        // 收货过账新建 inv_balance 时 base_uom 非空，必须在此填充，不能依赖非表字段 baseUnitName
        Map<Long, Material> materialById = materialInfoFiller.loadMaterials(lines.stream()
                .filter(Objects::nonNull).map(OsOrderDetailSaveDTO::getMaterialId).toList());
        Map<Long, String> unitNames = materialInfoFiller.loadUnitNames(materialById.values().stream()
                .map(Material::getBaseUnitId).toList());
        int index = 1;
        for (OsOrderDetailSaveDTO line : lines)
        {
            if (line == null)
            {
                throw new ServiceException("OS_ORDER_DETAIL_INVALID: 第 " + index + " 行明细为空");
            }
            if (!StringUtils.hasText(line.getSubcontractMode())
                    || !MODES.contains(line.getSubcontractMode()))
            {
                throw new ServiceException("OS_ORDER_MODE_INVALID: 第 " + index + " 行委外模式只支持 PROCESS / PRODUCT");
            }
            int lineNo = line.getLineNo() == null ? index : line.getLineNo();
            if (!usedLineNos.add(lineNo))
            {
                throw new ServiceException("OS_ORDER_LINE_NO_DUP: 明细行号重复：" + lineNo);
            }
            Material material = line.getMaterialId() == null ? null : materialById.get(line.getMaterialId());
            if (material == null)
            {
                throw new ServiceException("OS_ORDER_MATERIAL_NOT_FOUND: 第 " + index + " 行物料不存在或已删除");
            }
            String unitName = unitNames.get(material.getBaseUnitId());
            if (!StringUtils.hasText(unitName))
            {
                throw new ServiceException("OS_ORDER_UNIT_MISSING: 第 " + index
                        + " 行物料单位未配置字典 erp_material_unit");
            }
            BigDecimal planQty = nz(line.getPlanQty());
            if (planQty.signum() <= 0)
            {
                throw new ServiceException("OS_ORDER_QTY_INVALID: 第 " + index + " 行计价数量必须大于 0");
            }
            BigDecimal unitPrice = nz(line.getUnitPrice());
            if (unitPrice.signum() < 0)
            {
                throw new ServiceException("OS_ORDER_PRICE_INVALID: 第 " + index + " 行单价不能为负");
            }
            BigDecimal lineTaxRate = line.getTaxRate() == null ? order.getTaxRate() : line.getTaxRate();

            OsOrderDetail detail = new OsOrderDetail();
            detail.setOrderId(order.getId());
            detail.setLineNo(lineNo);
            detail.setSubcontractMode(line.getSubcontractMode());
            detail.setMaterialId(material.getId());
            detail.setMaterialCode(material.getMaterialCode());
            detail.setMaterialName(material.getMaterialName());
            detail.setSpecModel(material.getSpecModel());
            detail.setProcessId(line.getProcessId());
            detail.setProcessName(line.getProcessName());
            detail.setWoId(line.getWoId());
            detail.setWoNo(line.getWoNo());
            detail.setWoRoutingId(line.getWoRoutingId());
            detail.setBomId(line.getBomId());
            detail.setUnitId(material.getBaseUnitId());
            detail.setUnitName(unitName);
            detail.setPlanQty(planQty);
            detail.setReceivedQty(ZERO);
            detail.setQualifiedQty(ZERO);
            detail.setRejectedQty(ZERO);
            detail.setScrapQty(ZERO);
            detail.setPricingBasis(StringUtils.hasText(line.getPricingBasis()) ? line.getPricingBasis() : "PER_UNIT");
            detail.setUnitPrice(unitPrice);
            detail.setTaxRate(lineTaxRate);
            detail.setExpectedDate(line.getExpectedDate() == null ? order.getExpectedDate() : line.getExpectedDate());
            detail.setLineStatus(LINE_PENDING);
            detail.setRemark(line.getRemark());
            details.add(detail);
            index++;
        }
        return details;
    }

    private void insertOperations(Long orderId, Long detailId, OsOrderDetailSaveDTO lineDto, String operator)
    {
        List<OsOrderOperationSaveDTO> operations = lineDto.getOperations() == null
                ? new ArrayList<>() : lineDto.getOperations();
        if (MODE_PROCESS.equals(lineDto.getSubcontractMode()) && operations.isEmpty())
        {
            throw new ServiceException("OS_ORDER_OPERATION_REQUIRED: 工序委外行必须录入至少一道工序");
        }
        Set<Integer> usedSeq = new HashSet<>();
        int seq = 1;
        for (OsOrderOperationSaveDTO op : operations)
        {
            if (op == null)
            {
                throw new ServiceException("OS_ORDER_OPERATION_INVALID: 工序行不能为空");
            }
            int operationSeq = op.getOperationSeq() == null ? seq : op.getOperationSeq();
            if (!usedSeq.add(operationSeq))
            {
                throw new ServiceException("OS_ORDER_OPERATION_SEQ_DUP: 工序序号重复：" + operationSeq);
            }
            if (!StringUtils.hasText(op.getOperationName()))
            {
                throw new ServiceException("OS_ORDER_OPERATION_NAME_REQUIRED: 工序名称不能为空");
            }
            BigDecimal planQty = op.getPlanQty() == null ? nz(lineDto.getPlanQty()) : op.getPlanQty();
            BigDecimal unitPrice = nz(op.getUnitPrice());
            if (planQty.signum() <= 0)
            {
                throw new ServiceException("OS_ORDER_OPERATION_QTY_INVALID: 工序计划数量必须大于 0");
            }
            if (unitPrice.signum() < 0)
            {
                throw new ServiceException("OS_ORDER_OPERATION_PRICE_INVALID: 工序单价不能为负");
            }
            OsOrderOperation entity = new OsOrderOperation();
            entity.setOrderId(orderId);
            entity.setOrderDetailId(detailId);
            entity.setOperationSeq(operationSeq);
            entity.setOperationCode(op.getOperationCode());
            entity.setOperationName(op.getOperationName());
            entity.setPlanQty(planQty);
            entity.setCompletedQty(ZERO);
            entity.setUnitPrice(unitPrice);
            entity.setAmount(planQty.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP));
            entity.setTechRequirement(op.getTechRequirement());
            entity.setStatus(LINE_PENDING);
            entity.setRemark(op.getRemark());
            entity.setCreateBy(operator);
            entity.setUpdateBy(operator);
            operationMapper.insert(entity);
            seq = Math.max(seq, operationSeq) + 1;
        }
    }

    private void insertMaterials(Long orderId, Long detailId, BigDecimal detailPlanQty,
            OsOrderDetailSaveDTO lineDto, String operator)
    {
        List<OsOrderMaterialSaveDTO> materials = lineDto.getMaterials() == null
                ? new ArrayList<>() : lineDto.getMaterials();
        // 同 buildDetails：用料行单位名同样需要从字典填充，发料台账与退补料入库都依赖它
        Map<Long, Material> materialById = materialInfoFiller.loadMaterials(materials.stream()
                .filter(Objects::nonNull).map(OsOrderMaterialSaveDTO::getMaterialId).toList());
        Map<Long, String> unitNames = materialInfoFiller.loadUnitNames(materialById.values().stream()
                .map(Material::getBaseUnitId).toList());
        Set<Integer> usedLineNos = new HashSet<>();
        int index = 1;
        for (OsOrderMaterialSaveDTO dto : materials)
        {
            if (dto == null)
            {
                throw new ServiceException("OS_ORDER_MATERIAL_INVALID: 用料行不能为空");
            }
            if (!SUPPLY_COMPANY.equals(dto.getSupplyMode()) && !SUPPLY_SUPPLIER.equals(dto.getSupplyMode()))
            {
                throw new ServiceException("OS_ORDER_SUPPLY_MODE_INVALID: 供料方式只支持 COMPANY / SUPPLIER");
            }
            Material material = dto.getMaterialId() == null ? null : materialById.get(dto.getMaterialId());
            if (material == null)
            {
                throw new ServiceException("OS_ORDER_MATERIAL_NOT_FOUND: 第 " + index + " 条用料物料不存在或已删除");
            }
            String unitName = unitNames.get(material.getBaseUnitId());
            if (!StringUtils.hasText(unitName))
            {
                throw new ServiceException("OS_ORDER_UNIT_MISSING: 第 " + index
                        + " 条用料物料单位未配置字典 erp_material_unit");
            }
            BigDecimal perQty = dto.getPerQty() == null ? BigDecimal.ONE : dto.getPerQty();
            BigDecimal lossRate = nz(dto.getLossRate());
            if (perQty.signum() < 0 || lossRate.signum() < 0)
            {
                throw new ServiceException("OS_ORDER_LOSS_RATE_INVALID: 单件用量与损耗率不能为负");
            }
            int lineNo = dto.getLineNo() == null ? index : dto.getLineNo();
            if (!usedLineNos.add(lineNo))
            {
                throw new ServiceException("OS_ORDER_MATERIAL_LINE_DUP: 用料行号重复：" + lineNo);
            }
            OsOrderMaterial entity = new OsOrderMaterial();
            entity.setOrderId(orderId);
            entity.setOrderDetailId(detailId);
            entity.setLineNo(lineNo);
            entity.setSupplyMode(dto.getSupplyMode());
            entity.setMaterialId(material.getId());
            entity.setMaterialCode(material.getMaterialCode());
            entity.setMaterialName(material.getMaterialName());
            entity.setSpecModel(material.getSpecModel());
            entity.setUnitId(material.getBaseUnitId());
            entity.setUnitName(unitName);
            entity.setPerQty(perQty);
            entity.setLossRate(lossRate);
            entity.setPlanQty(detailPlanQty.multiply(perQty).multiply(BigDecimal.ONE.add(lossRate))
                    .setScale(6, RoundingMode.HALF_UP));
            entity.setIssuedQty(ZERO);
            entity.setReturnedQty(ZERO);
            entity.setConsumedQty(ZERO);
            entity.setScrapQty(ZERO);
            entity.setUnitCost(nz(dto.getUnitCost()));
            entity.setRemark(dto.getRemark());
            entity.setCreateBy(operator);
            entity.setUpdateBy(operator);
            materialMapper.insert(entity);
            index++;
        }
    }

    private void insertMolds(Long orderId, Long detailId, OsOrderDetailSaveDTO lineDto, String operator)
    {
        List<OsOrderMoldSaveDTO> molds = lineDto.getMolds() == null ? new ArrayList<>() : lineDto.getMolds();
        for (OsOrderMoldSaveDTO dto : molds)
        {
            if (dto == null || dto.getAssetId() == null)
            {
                throw new ServiceException("OS_ORDER_MOLD_ASSET_REQUIRED: 模具行必须选择资产");
            }
            AssetInfo asset = assetInfoMapper.selectById(dto.getAssetId());
            if (asset == null)
            {
                throw new ServiceException("OS_ORDER_MOLD_ASSET_NOT_FOUND: 模具资产不存在或已删除：" + dto.getAssetId());
            }
            String owner = StringUtils.hasText(dto.getMoldOwner()) ? dto.getMoldOwner() : MOLD_OWNER_COMPANY;
            if (!SUPPLY_COMPANY.equals(owner) && !SUPPLY_SUPPLIER.equals(owner))
            {
                throw new ServiceException("OS_ORDER_MOLD_OWNER_INVALID: 模具归属只支持 COMPANY / SUPPLIER");
            }
            Integer cavityCount = dto.getCavityCount() == null ? 1 : dto.getCavityCount();
            if (cavityCount < 1)
            {
                throw new ServiceException("OS_ORDER_MOLD_CAVITY_INVALID: 型腔数最小为 1");
            }
            Integer lifeShots = dto.getLifeShots() == null ? 0 : dto.getLifeShots();
            if (lifeShots < 0)
            {
                throw new ServiceException("OS_ORDER_MOLD_LIFE_INVALID: 寿命模次不能为负");
            }
            OsOrderMold entity = new OsOrderMold();
            entity.setOrderId(orderId);
            entity.setOrderDetailId(detailId);
            entity.setAssetId(asset.getId());
            entity.setAssetCode(asset.getAssetCode());
            entity.setAssetName(asset.getAssetName());
            entity.setMoldOwner(owner);
            entity.setCavityCount(cavityCount);
            entity.setLifeShots(lifeShots);
            entity.setAccumulatedShots(0);
            entity.setMoldStatus(MOLD_AT_COMPANY);
            entity.setRemark(dto.getRemark());
            entity.setCreateBy(operator);
            entity.setUpdateBy(operator);
            orderMoldMapper.insert(entity);
        }
    }

    private void deleteChildRows(Long orderId)
    {
        operationMapper.deletePhysicallyByOrderId(orderId);
        materialMapper.deletePhysicallyByOrderId(orderId);
        orderMoldMapper.deletePhysicallyByOrderId(orderId);
    }

    /**
     * 超损未处理：存在非 HANDLED 的 OVER_LOSS 预警，且对应明细没有 MATERIAL_DEDUCT 费用。
     */
    private boolean hasUnhandledOverLoss(Long orderId)
    {
        List<OsAlertLog> alerts = alertLogMapper.selectList(new LambdaQueryWrapper<OsAlertLog>()
                .eq(OsAlertLog::getOrderId, orderId)
                .eq(OsAlertLog::getAlertType, ALERT_OVER_LOSS)
                .ne(OsAlertLog::getHandleStatus, ALERT_HANDLED));
        if (alerts.isEmpty())
        {
            return false;
        }
        Set<Long> deductedDetailIds = new HashSet<>();
        for (OsCostRecord cost : costRecordMapper.selectList(new LambdaQueryWrapper<OsCostRecord>()
                .eq(OsCostRecord::getOrderId, orderId)
                .eq(OsCostRecord::getFeeType, FEE_MATERIAL_DEDUCT)))
        {
            if (cost.getOrderDetailId() != null)
            {
                deductedDetailIds.add(cost.getOrderDetailId());
            }
        }
        for (OsAlertLog alert : alerts)
        {
            Long detailId = alert.getOrderDetailId();
            if (detailId == null)
            {
                if (deductedDetailIds.isEmpty())
                {
                    return true;
                }
            }
            else if (!deductedDetailIds.contains(detailId))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * 外协仓负库存：该供应商 + 订单本厂供料物料按物料聚合后的余额存在 qty &lt; 0
     * （防御性检查，引擎正常不产生负数；必须跨批次/库位聚合，单行判负会误报）。
     */
    private boolean hasNegativeOutsideStock(OsOrder order, List<OsOrderMaterial> materials)
    {
        Set<Long> materialIds = new HashSet<>();
        for (OsOrderMaterial material : materials)
        {
            if (SUPPLY_COMPANY.equals(material.getSupplyMode()) && material.getMaterialId() != null)
            {
                materialIds.add(material.getMaterialId());
            }
        }
        if (order.getSupplierId() == null || materialIds.isEmpty())
        {
            return false;
        }
        List<InvOutsideStock> rows = outsideStockMapper.selectList(new LambdaQueryWrapper<InvOutsideStock>()
                .eq(InvOutsideStock::getSupplierId, order.getSupplierId())
                .in(InvOutsideStock::getMaterialId, materialIds));
        Map<Long, BigDecimal> totals = new HashMap<>();
        for (InvOutsideStock row : rows)
        {
            totals.merge(row.getMaterialId(), nz(row.getQty()), BigDecimal::add);
        }
        for (BigDecimal total : totals.values())
        {
            if (total.signum() < 0)
            {
                return true;
            }
        }
        return false;
    }

    /**
     * 未归还模具流转：按模具取最新一条流转记录，最新为 OUT 即未归还；
     * 不能用「历史存在 RETURN」判已归还，否则二次借出会被旧归还记录掩盖。
     */
    private boolean hasOpenMoldTransfer(Long orderId)
    {
        List<OsMoldTransfer> transfers = moldTransferMapper.selectList(new LambdaQueryWrapper<OsMoldTransfer>()
                .eq(OsMoldTransfer::getOrderId, orderId)
                .orderByDesc(OsMoldTransfer::getId));
        Map<Long, OsMoldTransfer> latestByMold = new HashMap<>();
        for (OsMoldTransfer transfer : transfers)
        {
            if (transfer.getOrderMoldId() == null)
            {
                if (TRANSFER_OUT.equals(transfer.getTransferType()))
                {
                    return true;
                }
                continue;
            }
            latestByMold.putIfAbsent(transfer.getOrderMoldId(), transfer);
        }
        for (OsMoldTransfer latest : latestByMold.values())
        {
            if (TRANSFER_OUT.equals(latest.getTransferType()))
            {
                return true;
            }
        }
        return false;
    }

    private Site requireInWarehouse(Long inWarehouseId)
    {
        Site site = inWarehouseId == null ? null : siteMapper.selectById(inWarehouseId);
        if (site == null)
        {
            throw new ServiceException("OS_IN_WAREHOUSE_NOT_FOUND: 收货仓不存在或已删除");
        }
        if (!SITE_WAREHOUSE.equals(site.getPrimaryUsage()))
        {
            throw new ServiceException("OS_IN_WAREHOUSE_USAGE_INVALID: 收货仓必须是用途为 WAREHOUSE 的地点");
        }
        return site;
    }

    private OsOutsideWarehouse requireOutsideWarehouse(Long outWarehouseId, Long supplierId)
    {
        OsOutsideWarehouse mapping = outsideWarehouseMapper.selectOne(new LambdaQueryWrapper<OsOutsideWarehouse>()
                .eq(OsOutsideWarehouse::getWarehouseSiteId, outWarehouseId)
                .eq(OsOutsideWarehouse::getStatus, OUTSIDE_ENABLED)
                .last("LIMIT 1"));
        if (mapping == null)
        {
            throw new ServiceException("OS_OUT_WAREHOUSE_NOT_MAPPED: 外协仓未配置供应商映射或已停用");
        }
        if (!mapping.getSupplierId().equals(supplierId))
        {
            throw new ServiceException("OS_OUT_WAREHOUSE_SUPPLIER_MISMATCH: 外协仓映射的供应商与订单供应商不一致");
        }
        return mapping;
    }

    private OsOrder lockOrder(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("OS_ORDER_ID_REQUIRED: 订单ID不能为空");
        }
        OsOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null)
        {
            throw new ServiceException("OS_ORDER_NOT_FOUND: 订单不存在或已删除");
        }
        return order;
    }

    private OsOrder requireOrder(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("OS_ORDER_ID_REQUIRED: 订单ID不能为空");
        }
        OsOrder order = orderMapper.selectById(id);
        if (order == null)
        {
            throw new ServiceException("OS_ORDER_NOT_FOUND: 订单不存在或已删除");
        }
        return order;
    }

    private List<OsOrderDetail> selectDetails(Long orderId)
    {
        return detailMapper.selectList(new LambdaQueryWrapper<OsOrderDetail>()
                .eq(OsOrderDetail::getOrderId, orderId)
                .orderByAsc(OsOrderDetail::getLineNo));
    }

    private List<OsOrderMaterial> selectMaterials(Long orderId)
    {
        return materialMapper.selectList(new LambdaQueryWrapper<OsOrderMaterial>()
                .eq(OsOrderMaterial::getOrderId, orderId)
                .orderByAsc(OsOrderMaterial::getOrderDetailId)
                .orderByAsc(OsOrderMaterial::getLineNo));
    }

    private static OsOrderDetailSaveDTO newline(int lineNo, Long materialId, BigDecimal planQty)
    {
        OsOrderDetailSaveDTO line = new OsOrderDetailSaveDTO();
        line.setLineNo(lineNo);
        line.setSubcontractMode(MODE_PRODUCT);
        line.setMaterialId(materialId);
        line.setPlanQty(planQty);
        line.setPricingBasis("PER_UNIT");
        line.setUnitPrice(ZERO);
        return line;
    }

    private static <T> long count(com.baomidou.mybatisplus.core.mapper.BaseMapper<T> mapper,
            com.baomidou.mybatisplus.core.conditions.Wrapper<T> wrapper)
    {
        Long value = mapper.selectCount(wrapper);
        return value == null ? 0L : value;
    }

    private static BigDecimal sumCompanyIssued(List<OsOrderMaterial> materials)
    {
        BigDecimal total = ZERO;
        for (OsOrderMaterial material : materials)
        {
            if (SUPPLY_COMPANY.equals(material.getSupplyMode()))
            {
                total = total.add(nz(material.getIssuedQty()));
            }
        }
        return total;
    }

    private static BigDecimal sumDetail(List<OsOrderDetail> details, String field)
    {
        BigDecimal total = ZERO;
        for (OsOrderDetail detail : details)
        {
            switch (field)
            {
                case "received":
                    total = total.add(nz(detail.getReceivedQty()));
                    break;
                case "qualified":
                    total = total.add(nz(detail.getQualifiedQty()));
                    break;
                case "rejected":
                    total = total.add(nz(detail.getRejectedQty()));
                    break;
                default:
                    total = total.add(nz(detail.getScrapQty()));
                    break;
            }
        }
        return total;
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
