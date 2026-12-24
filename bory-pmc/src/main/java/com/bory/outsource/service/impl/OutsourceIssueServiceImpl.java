package com.bory.outsource.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.dto.OutboundCommand;
import com.bory.inventory.domain.dto.OutboundLine;
import com.bory.inventory.service.IInventoryAllocationService;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.outsource.domain.OsMaterialIssue;
import com.bory.outsource.domain.OsMaterialIssueDetail;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderMaterial;
import com.bory.outsource.domain.dto.OsIssueLineDTO;
import com.bory.outsource.domain.dto.OsIssueSaveDTO;
import com.bory.outsource.domain.dto.OutsideStockCommand;
import com.bory.outsource.domain.support.OutsourceOrderRules;
import com.bory.outsource.domain.vo.OsMaterialIssueDetailVO;
import com.bory.outsource.mapper.OsMaterialIssueDetailMapper;
import com.bory.outsource.mapper.OsMaterialIssueMapper;
import com.bory.outsource.mapper.OsOrderMapper;
import com.bory.outsource.mapper.OsOrderMaterialMapper;
import com.bory.outsource.service.IOutsourceIssueService;
import com.bory.outsource.service.IOutsourceOrderService;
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
 * 委外发料服务实现。
 * <p>草稿只落单据不改库存；确认发料在同一事务内完成四步：库存出库过账、外协仓入仓台账、
 * 用料已发量与成本回填、订单执行状态刷新。需求余额按用料行聚合比较，
 * 同一用料多行发料时逐行扣减剩余余额，避免分批提交绕过上限。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class OutsourceIssueServiceImpl implements IOutsourceIssueService
{
    private static final String RULE_ISSUE = "OUTSOURCE_ISSUE";

    private static final String DOC_DRAFT = "DRAFT";

    private static final String DOC_CONFIRMED = "CONFIRMED";

    private static final String SUPPLY_COMPANY = "COMPANY";

    private static final String STOCK_AVAILABLE = "AVAILABLE";

    private static final String SITE_WAREHOUSE = "WAREHOUSE";

    private static final String DOC_TYPE_OUTSOURCE_ISSUE = "OUTSOURCE_ISSUE";

    private static final String BIZ_ISSUE = "ISSUE";

    private static final String TXN_ISSUE_IN = "ISSUE_IN";

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    @Autowired
    private OsMaterialIssueMapper issueMapper;

    @Autowired
    private OsMaterialIssueDetailMapper detailMapper;

    @Autowired
    private OsOrderMapper orderMapper;

    @Autowired
    private OsOrderMaterialMapper orderMaterialMapper;

    @Autowired
    private IInventoryAllocationService allocationService;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private IInventoryPostingService postingService;

    @Autowired
    private OutsideStockDomainService outsideStockDomainService;

    @Autowired
    private IOutsourceOrderService orderService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private SiteMapper siteMapper;

    @Override
    public IPage<OsMaterialIssue> selectIssuePage(Page<OsMaterialIssue> page, OsMaterialIssue query)
    {
        OsMaterialIssue q = query == null ? new OsMaterialIssue() : query;
        LambdaQueryWrapper<OsMaterialIssue> wrapper = new LambdaQueryWrapper<OsMaterialIssue>()
                .eq(q.getOrderId() != null, OsMaterialIssue::getOrderId, q.getOrderId())
                .eq(StringUtils.hasText(q.getIssueStatus()), OsMaterialIssue::getIssueStatus, q.getIssueStatus());
        if (StringUtils.hasText(q.getIssueNo()))
        {
            wrapper.like(OsMaterialIssue::getIssueNo, q.getIssueNo().trim());
        }
        Map<String, Object> params = q.getParams();
        Date begin = toDateSafely(params.get("beginTime"));
        Date end = toDateSafely(params.get("endTime"));
        if (begin != null)
        {
            wrapper.ge(OsMaterialIssue::getIssueDate, toLocalDate(begin));
        }
        if (end != null)
        {
            wrapper.lt(OsMaterialIssue::getIssueDate, toLocalDate(end).plusDays(1));
        }
        wrapper.orderByDesc(OsMaterialIssue::getGmtCreate).orderByDesc(OsMaterialIssue::getId);
        return issueMapper.selectPage(page, wrapper);
    }

    @Override
    public OsMaterialIssueDetailVO selectIssueDetail(Long id)
    {
        OsMaterialIssue issue = requireIssue(id);
        OsMaterialIssueDetailVO vo = new OsMaterialIssueDetailVO();
        vo.setIssue(issue);
        vo.setDetails(selectDetails(id));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveIssue(OsIssueSaveDTO dto, String operator)
    {
        if (dto == null)
        {
            throw new ServiceException("OS_ISSUE_SAVE_REQUIRED: 发料单保存参数不能为空");
        }
        if (dto.getLines() == null || dto.getLines().isEmpty())
        {
            throw new ServiceException("OS_ISSUE_DETAIL_REQUIRED: 发料单明细不能为空");
        }
        OsMaterialIssue issue;
        OsOrder order;
        boolean create = dto.getId() == null;
        if (create)
        {
            if (dto.getOrderId() == null)
            {
                throw new ServiceException("OS_ISSUE_ORDER_REQUIRED: 委外订单不能为空");
            }
            order = lockOrder(dto.getOrderId());
            requireOrderStatus(order);
            requireOutWarehouse(dto.getOutWarehouseId());
            issue = new OsMaterialIssue();
            issue.setIssueNo(businessCodeService.generate(RULE_ISSUE));
            issue.setOrderId(order.getId());
            issue.setSupplierId(order.getSupplierId());
            issue.setOutWarehouseId(dto.getOutWarehouseId());
            issue.setIssueStatus(DOC_DRAFT);
            issue.setCreateBy(operator);
        }
        else
        {
            issue = lockIssue(dto.getId());
            if (!DOC_DRAFT.equals(issue.getIssueStatus()))
            {
                throw new ServiceException("OS_ISSUE_CONFIRMED_LOCK: 已确认的发料单不允许修改");
            }
            if (dto.getOrderId() != null && !dto.getOrderId().equals(issue.getOrderId()))
            {
                throw new ServiceException("OS_ISSUE_ORDER_IMMUTABLE: 发料单所属订单不允许变更");
            }
            order = lockOrder(issue.getOrderId());
            requireOrderStatus(order);
            if (dto.getOutWarehouseId() != null && !dto.getOutWarehouseId().equals(issue.getOutWarehouseId()))
            {
                requireOutWarehouse(dto.getOutWarehouseId());
                issue.setOutWarehouseId(dto.getOutWarehouseId());
            }
        }
        issue.setIssueDate(dto.getIssueDate() == null ? LocalDate.now() : dto.getIssueDate());
        issue.setRemark(dto.getRemark());
        issue.setUpdateBy(operator);

        Map<Long, OsOrderMaterial> materialById = loadMaterials(order.getId());
        List<OsMaterialIssueDetail> details = buildDetails(dto.getLines(), issue, materialById);

        if (create)
        {
            issueMapper.insert(issue);
        }
        else
        {
            issueMapper.updateById(issue);
            deleteDetails(issue.getId());
        }
        for (OsMaterialIssueDetail detail : details)
        {
            detail.setIssueId(issue.getId());
            detailMapper.insert(detail);
        }
        return issue.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeIssue(Long id, String operator)
    {
        OsMaterialIssue issue = lockIssue(id);
        if (!DOC_DRAFT.equals(issue.getIssueStatus()))
        {
            throw new ServiceException("OS_ISSUE_CONFIRMED_LOCK: 仅草稿发料单允许删除");
        }
        deleteDetails(id);
        issueMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmIssue(Long id, String operator)
    {
        OsMaterialIssue issue = lockIssue(id);
        if (DOC_CONFIRMED.equals(issue.getIssueStatus()))
        {
            throw new ServiceException("OS_ISSUE_CONFIRMED_LOCK: 发料单已确认，不允许重复操作");
        }
        if (!DOC_DRAFT.equals(issue.getIssueStatus()))
        {
            throw new ServiceException("OS_ISSUE_STATUS_INVALID: 仅草稿发料单允许确认");
        }
        List<OsMaterialIssueDetail> details = selectDetails(id);
        if (details.isEmpty())
        {
            throw new ServiceException("OS_ISSUE_DETAIL_REQUIRED: 发料单明细不能为空");
        }
        OsOrder order = lockOrder(issue.getOrderId());
        requireOrderStatus(order);
        Map<Long, OsOrderMaterial> materialById = loadMaterials(order.getId());
        // ERP 出库侧批次口径：以物料主档 is_batch 为准，与入库/其它出库路径一致，否则非批次物料按单据批次锁不到结存
        Map<Long, Material> materialMasters = loadMaterialMasters(details);
        Map<Long, BigDecimal> remaining = new HashMap<>();
        for (OsOrderMaterial material : materialById.values())
        {
            remaining.put(material.getId(), nz(material.getPlanQty())
                    .subtract(nz(material.getIssuedQty())).add(nz(material.getReturnedQty())));
        }
        for (OsMaterialIssueDetail detail : details)
        {
            OsOrderMaterial material = materialById.get(detail.getOrderMaterialId());
            if (material == null || !SUPPLY_COMPANY.equals(material.getSupplyMode()))
            {
                throw new ServiceException("OS_ISSUE_MATERIAL_INVALID: 第 " + detail.getLineNo()
                        + " 行用料不存在、不属于该订单或非本厂供料");
            }
            BigDecimal qty = nz(detail.getQty());
            if (qty.signum() <= 0)
            {
                throw new ServiceException("OS_ISSUE_QTY_INVALID: 第 " + detail.getLineNo() + " 行发料数量必须大于 0");
            }
            BigDecimal left = remaining.get(material.getId());
            if (qty.compareTo(left) > 0)
            {
                throw new ServiceException("OS_ISSUE_QTY_EXCEED: 第 " + detail.getLineNo() + " 行发料量 "
                        + qty.toPlainString() + " 超过需求余额 " + left.toPlainString());
            }
            remaining.put(material.getId(), left.subtract(qty));
        }

        // 同结存键（物料 + 库区 + 库位 + 批次）的明细先合并再校验：
        // 逐行校验时每行都不超可用、合计却可能超发，按结存键加锁一次校验才能提前拦住
        Map<BalanceKey, List<OsMaterialIssueDetail>> balanceGroups = new LinkedHashMap<>();
        for (OsMaterialIssueDetail detail : details)
        {
            BalanceKey key = new BalanceKey(detail.getMaterialId(), detail.getZoneSiteId(),
                    detail.getLocationSiteId(), resolveLotNo(materialMasters.get(detail.getMaterialId()),
                            detail.getLotNo()));
            balanceGroups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(detail);
        }
        Map<BalanceKey, InventoryBalance> balances = new HashMap<>();
        for (Map.Entry<BalanceKey, List<OsMaterialIssueDetail>> entry : balanceGroups.entrySet())
        {
            balances.put(entry.getKey(), requireGroupBalance(issue.getOutWarehouseId(), entry.getKey(), entry.getValue()));
        }

        OutboundCommand outbound = buildOutboundCommand(issue, order, operator);
        // 用料 unit_cost 按累计已发量加权回填，避免分批发料成本随最后一批漂移
        Map<Long, BigDecimal> issuedQtyByMaterial = new HashMap<>();
        Map<Long, BigDecimal> issuedCostByMaterial = new HashMap<>();
        for (OsMaterialIssueDetail detail : details)
        {
            InventoryBalance balance = balances.get(new BalanceKey(detail.getMaterialId(), detail.getZoneSiteId(),
                    detail.getLocationSiteId(), resolveLotNo(materialMasters.get(detail.getMaterialId()),
                            detail.getLotNo())));
            BigDecimal unitCost = nz(balance.getUnitCost());
            detail.setUnitCost(unitCost);
            if (StringUtils.hasText(balance.getWarehouseName()))
            {
                detail.setWarehouseName(balance.getWarehouseName());
            }
            if (StringUtils.hasText(balance.getLocationName()))
            {
                detail.setLocationName(balance.getLocationName());
            }
            if (!StringUtils.hasText(detail.getSpecModel()))
            {
                detail.setSpecModel(balance.getSpecModel());
            }
            issuedQtyByMaterial.merge(detail.getOrderMaterialId(), nz(detail.getQty()), BigDecimal::add);
            issuedCostByMaterial.merge(detail.getOrderMaterialId(),
                    nz(detail.getQty()).multiply(unitCost), BigDecimal::add);
        }
        List<OutboundLine> lines = new ArrayList<>(details.size());
        for (OsMaterialIssueDetail detail : details)
        {
            OutboundLine line = new OutboundLine();
            line.setLineNo(detail.getLineNo());
            line.setDocLineId(detail.getId());
            line.setMaterialId(detail.getMaterialId());
            line.setMaterialCode(detail.getMaterialCode());
            line.setMaterialName(detail.getMaterialName());
            line.setBaseUom(baseUomOf(materialById.get(detail.getOrderMaterialId())));
            line.setQty(nz(detail.getQty()));
            line.setZoneSiteId(detail.getZoneSiteId());
            line.setLocationSiteId(detail.getLocationSiteId());
            line.setLotNo(resolveLotNo(materialMasters.get(detail.getMaterialId()), detail.getLotNo()));
            line.setStockStatus(STOCK_AVAILABLE);
            lines.add(line);
        }
        outbound.setLines(lines);
        int written = postingService.postOutbound(outbound);
        if (written == 0)
        {
            throw new ServiceException("OS_ISSUE_POSTING_REPLAY: 发料出库流水已存在（可能上次确认中断），请核对单据状态后再操作");
        }
        if (written != details.size())
        {
            throw new ServiceException("OS_ISSUE_POSTING_PARTIAL: 发料出库流水仅写入 " + written + "/"
                    + details.size() + " 行，请检查库存流水完整性");
        }

        for (OsMaterialIssueDetail detail : details)
        {
            OsOrderMaterial material = materialById.get(detail.getOrderMaterialId());
            OutsideStockCommand command = buildOutsideStockCommand(issue, detail, material, operator);
            Long txnId = outsideStockDomainService.receiveIn(command);
            OsMaterialIssueDetail update = new OsMaterialIssueDetail();
            update.setId(detail.getId());
            update.setUnitCost(detail.getUnitCost());
            update.setWarehouseName(detail.getWarehouseName());
            update.setLocationName(detail.getLocationName());
            update.setSpecModel(detail.getSpecModel());
            update.setOutsideTxnId(txnId);
            update.setUpdateBy(operator);
            detailMapper.updateById(update);
        }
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
        if (OutsourceOrderRules.STATUS_APPROVED.equals(order.getOrderStatus()))
        {
            OsOrder update = new OsOrder();
            update.setId(order.getId());
            update.setOrderStatus(OutsourceOrderRules.STATUS_IN_PROGRESS);
            update.setUpdateBy(operator);
            orderMapper.updateById(update);
        }
        orderService.refreshOrderStatus(order.getId(), operator);

        OsMaterialIssue update = new OsMaterialIssue();
        update.setId(issue.getId());
        update.setIssueStatus(DOC_CONFIRMED);
        update.setConfirmedBy(operator);
        update.setConfirmedTime(new Date());
        update.setUpdateBy(operator);
        issueMapper.updateById(update);
    }

    private OutboundCommand buildOutboundCommand(OsMaterialIssue issue, OsOrder order, String operator)
    {
        OutboundCommand command = new OutboundCommand();
        command.setDocType(DOC_TYPE_OUTSOURCE_ISSUE);
        command.setDocId(issue.getId());
        command.setDocNo(issue.getIssueNo());
        command.setBizType(BIZ_ISSUE);
        command.setSourceDocNo(order.getOrderNo());
        command.setWarehouseSiteId(issue.getOutWarehouseId());
        command.setBizDate(issue.getIssueDate() == null ? LocalDate.now() : issue.getIssueDate());
        command.setOperator(operator);
        return command;
    }

    private OutsideStockCommand buildOutsideStockCommand(OsMaterialIssue issue, OsMaterialIssueDetail detail,
            OsOrderMaterial material, String operator)
    {
        OutsideStockCommand command = new OutsideStockCommand();
        command.setTxnType(TXN_ISSUE_IN);
        command.setBizType(BIZ_ISSUE);
        command.setBizNo(issue.getIssueNo());
        command.setDocId(issue.getId());
        command.setDocLineId(detail.getId());
        command.setOperator(operator);
        command.setWarehouseSiteId(issue.getOutWarehouseId());
        command.setSupplierId(issue.getSupplierId());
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
        command.setUnitCost(detail.getUnitCost());
        return command;
    }

    private InventoryBalance requireGroupBalance(Long warehouseSiteId, BalanceKey key,
            List<OsMaterialIssueDetail> group)
    {
        InventoryBalance balance = allocationService.lockBalance(key.materialId(), warehouseSiteId,
                key.zoneSiteId(), key.locationSiteId(), key.lotNo(), STOCK_AVAILABLE);
        if (balance == null)
        {
            throw new ServiceException("OS_ISSUE_STOCK_NOT_FOUND: 第 " + joinLineNos(group) + " 行物料["
                    + group.get(0).getMaterialCode() + "]在所选仓库/库位/批次下无可用库存");
        }
        if (group.size() == 1)
        {
            // 单行保持原提示口径，不因聚合改造改变既有文案
            OsMaterialIssueDetail detail = group.get(0);
            if (nz(balance.getAvailableQty()).compareTo(nz(detail.getQty())) < 0)
            {
                throw new ServiceException("OS_ISSUE_STOCK_SHORT: 第 " + detail.getLineNo() + " 行物料["
                        + detail.getMaterialCode() + "]可用库存 " + nz(balance.getAvailableQty()).toPlainString()
                        + " 小于本次发料 " + nz(detail.getQty()).toPlainString());
            }
            return balance;
        }
        BigDecimal totalQty = ZERO;
        for (OsMaterialIssueDetail detail : group)
        {
            totalQty = totalQty.add(nz(detail.getQty()));
        }
        if (nz(balance.getAvailableQty()).compareTo(totalQty) < 0)
        {
            throw new ServiceException("OS_ISSUE_STOCK_SHORT: 第 " + joinLineNos(group) + " 行物料["
                    + group.get(0).getMaterialCode() + "]可用库存 " + nz(balance.getAvailableQty()).toPlainString()
                    + " 小于本次发料合计 " + totalQty.toPlainString());
        }
        return balance;
    }

    private String joinLineNos(List<OsMaterialIssueDetail> group)
    {
        StringJoiner joiner = new StringJoiner("、");
        for (OsMaterialIssueDetail detail : group)
        {
            joiner.add(String.valueOf(detail.getLineNo()));
        }
        return joiner.toString();
    }

    /** 结存定位键：同一物料 + 库区 + 库位 + 批次指向同一条 inv_balance */
    private record BalanceKey(Long materialId, Long zoneSiteId, Long locationSiteId, String lotNo)
    {
    }

    private List<OsMaterialIssueDetail> buildDetails(List<OsIssueLineDTO> lines, OsMaterialIssue issue,
            Map<Long, OsOrderMaterial> materialById)
    {
        List<OsMaterialIssueDetail> details = new ArrayList<>(lines.size());
        Map<Long, Site> siteCache = new HashMap<>();
        Set<Integer> usedLineNos = new HashSet<>();
        int index = 1;
        for (OsIssueLineDTO line : lines)
        {
            if (line == null)
            {
                throw new ServiceException("OS_ISSUE_DETAIL_INVALID: 第 " + index + " 行明细为空");
            }
            OsOrderMaterial material = line.getOrderMaterialId() == null
                    ? null : materialById.get(line.getOrderMaterialId());
            if (material == null || !SUPPLY_COMPANY.equals(material.getSupplyMode()))
            {
                throw new ServiceException("OS_ISSUE_MATERIAL_INVALID: 第 " + index
                        + " 行用料不存在、不属于该订单或非本厂供料");
            }
            BigDecimal qty = nz(line.getQty());
            if (qty.signum() <= 0)
            {
                throw new ServiceException("OS_ISSUE_QTY_INVALID: 第 " + index + " 行发料数量必须大于 0");
            }
            if (line.getZoneSiteId() == null || line.getLocationSiteId() == null)
            {
                throw new ServiceException("OS_ISSUE_LOCATION_REQUIRED: 第 " + index + " 行出库库区与库位不能为空");
            }
            int lineNo = line.getLineNo() == null ? index : line.getLineNo();
            if (!usedLineNos.add(lineNo))
            {
                throw new ServiceException("OS_ISSUE_LINE_NO_DUP: 发料明细行号重复：" + lineNo);
            }
            OsMaterialIssueDetail detail = new OsMaterialIssueDetail();
            detail.setLineNo(lineNo);
            detail.setOrderMaterialId(material.getId());
            detail.setMaterialId(material.getMaterialId());
            detail.setMaterialCode(material.getMaterialCode());
            detail.setMaterialName(material.getMaterialName());
            detail.setSpecModel(material.getSpecModel());
            detail.setWarehouseSiteId(issue.getOutWarehouseId());
            detail.setWarehouseName(siteName(siteCache, issue.getOutWarehouseId()));
            detail.setZoneSiteId(line.getZoneSiteId());
            detail.setLocationSiteId(line.getLocationSiteId());
            detail.setLocationName(siteName(siteCache, line.getLocationSiteId()));
            detail.setLotNo(normalizeLotNo(line.getLotNo()));
            detail.setQty(qty);
            detail.setUnitCost(ZERO);
            details.add(detail);
            index++;
        }
        return details;
    }

    private Map<Long, OsOrderMaterial> loadMaterials(Long orderId)
    {
        List<OsOrderMaterial> materials = orderMaterialMapper.selectList(new LambdaQueryWrapper<OsOrderMaterial>()
                .eq(OsOrderMaterial::getOrderId, orderId)
                .orderByAsc(OsOrderMaterial::getOrderDetailId)
                .orderByAsc(OsOrderMaterial::getLineNo));
        Map<Long, OsOrderMaterial> materialById = new HashMap<>();
        for (OsOrderMaterial material : materials)
        {
            materialById.put(material.getId(), material);
        }
        return materialById;
    }

    private List<OsMaterialIssueDetail> selectDetails(Long issueId)
    {
        return detailMapper.selectList(new LambdaQueryWrapper<OsMaterialIssueDetail>()
                .eq(OsMaterialIssueDetail::getIssueId, issueId)
                .orderByAsc(OsMaterialIssueDetail::getLineNo)
                .orderByAsc(OsMaterialIssueDetail::getId));
    }

    private void deleteDetails(Long issueId)
    {
        detailMapper.delete(new LambdaQueryWrapper<OsMaterialIssueDetail>()
                .eq(OsMaterialIssueDetail::getIssueId, issueId));
    }

    private void requireOrderStatus(OsOrder order)
    {
        String status = order.getOrderStatus();
        if (!OutsourceOrderRules.STATUS_APPROVED.equals(status)
                && !OutsourceOrderRules.STATUS_IN_PROGRESS.equals(status))
        {
            throw new ServiceException("OS_ISSUE_ORDER_STATUS_INVALID: 仅已审核或执行中的订单允许发料");
        }
    }

    private void requireOutWarehouse(Long outWarehouseId)
    {
        if (outWarehouseId == null)
        {
            throw new ServiceException("OS_ISSUE_WAREHOUSE_REQUIRED: 发料仓不能为空");
        }
        Site site = siteMapper.selectById(outWarehouseId);
        if (site == null)
        {
            throw new ServiceException("OS_ISSUE_WAREHOUSE_NOT_FOUND: 发料仓不存在或已删除");
        }
        if (!SITE_WAREHOUSE.equals(site.getPrimaryUsage()))
        {
            throw new ServiceException("OS_ISSUE_WAREHOUSE_USAGE_INVALID: 发料仓必须是用途为 WAREHOUSE 的地点");
        }
    }

    private OsMaterialIssue requireIssue(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("OS_ISSUE_ID_REQUIRED: 发料单ID不能为空");
        }
        OsMaterialIssue issue = issueMapper.selectById(id);
        if (issue == null)
        {
            throw new ServiceException("OS_ISSUE_NOT_FOUND: 发料单不存在或已删除");
        }
        return issue;
    }

    private OsMaterialIssue lockIssue(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("OS_ISSUE_ID_REQUIRED: 发料单ID不能为空");
        }
        OsMaterialIssue issue = issueMapper.selectByIdForUpdate(id);
        if (issue == null)
        {
            throw new ServiceException("OS_ISSUE_NOT_FOUND: 发料单不存在或已删除");
        }
        return issue;
    }

    private OsOrder lockOrder(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("OS_ISSUE_ORDER_REQUIRED: 委外订单不能为空");
        }
        OsOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null)
        {
            throw new ServiceException("OS_ORDER_NOT_FOUND: 订单不存在或已删除");
        }
        return order;
    }

    private String siteName(Map<Long, Site> cache, Long siteId)
    {
        if (siteId == null)
        {
            return null;
        }
        Site site = cache.computeIfAbsent(siteId, siteMapper::selectById);
        return site == null ? null : site.getSiteName();
    }

    private static String baseUomOf(OsOrderMaterial material)
    {
        return material == null ? null : material.getUnitName();
    }

    private Map<Long, Material> loadMaterialMasters(List<OsMaterialIssueDetail> details)
    {
        Set<Long> materialIds = new LinkedHashSet<>();
        for (OsMaterialIssueDetail detail : details)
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
