package com.bory.outsource.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderChange;
import com.bory.outsource.domain.OsOrderDetail;
import com.bory.outsource.domain.OsOrderMaterial;
import com.bory.outsource.domain.OsReceipt;
import com.bory.outsource.domain.OsReceiptDetail;
import com.bory.outsource.domain.dto.OsChangeLineDTO;
import com.bory.outsource.domain.dto.OsOrderChangeSaveDTO;
import com.bory.outsource.domain.dto.OsOrderMaterialSaveDTO;
import com.bory.outsource.domain.support.OutsourceOrderRules;
import com.bory.outsource.mapper.OsOrderChangeMapper;
import com.bory.outsource.mapper.OsOrderDetailMapper;
import com.bory.outsource.mapper.OsOrderMapper;
import com.bory.outsource.mapper.OsOrderMaterialMapper;
import com.bory.outsource.mapper.OsReceiptDetailMapper;
import com.bory.outsource.mapper.OsReceiptMapper;
import com.bory.outsource.service.IOutsourceOrderChangeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 委外订单变更服务实现。
 * <p>发起变更只冻结前后快照（before = 订单头+明细+用料，after = 提交行），不动订单；
 * 审批通过才按 after 快照回写明细与用料，并交由 {@link OutsourceOrderRules#recalc} 重算金额。</p>
 * <p>变更单号不占用编码中心规则，固定为「订单号-C两位数序号」，由 uk_os_change_no 兜底并发重复。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class OutsourceOrderChangeServiceImpl implements IOutsourceOrderChangeService
{
    private static final String STATUS_DRAFT = "DRAFT";

    private static final String STATUS_APPROVED = "APPROVED";

    private static final String STATUS_REJECTED = "REJECTED";

    private static final String DOC_DRAFT = "DRAFT";

    private static final Set<String> CHANGE_TYPES = Set.of("QTY", "DELIVERY", "PRICE", "MATERIAL", "MIXED");

    private static final Set<String> CHANGEABLE_ORDER_STATUS = Set.of(
            OutsourceOrderRules.STATUS_APPROVED, OutsourceOrderRules.STATUS_IN_PROGRESS);

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    @Autowired
    private OsOrderChangeMapper changeMapper;

    @Autowired
    private OsOrderMapper orderMapper;

    @Autowired
    private OsOrderDetailMapper detailMapper;

    @Autowired
    private OsOrderMaterialMapper materialMapper;

    @Autowired
    private OsReceiptMapper receiptMapper;

    @Autowired
    private OsReceiptDetailMapper receiptDetailMapper;

    @Override
    public IPage<OsOrderChange> selectChangePage(Page<OsOrderChange> page, OsOrderChange query)
    {
        LambdaQueryWrapper<OsOrderChange> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            wrapper.eq(query.getOrderId() != null, OsOrderChange::getOrderId, query.getOrderId())
                    .eq(query.getChangeType() != null, OsOrderChange::getChangeType, query.getChangeType())
                    .eq(query.getAuditStatus() != null, OsOrderChange::getAuditStatus, query.getAuditStatus())
                    .like(query.getChangeNo() != null, OsOrderChange::getChangeNo, query.getChangeNo());
        }
        wrapper.orderByDesc(OsOrderChange::getGmtCreate).orderByDesc(OsOrderChange::getId);
        return changeMapper.selectPage(page, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createChange(OsOrderChangeSaveDTO dto, String operator)
    {
        validateCreate(dto);
        OsOrder order = lockOrder(dto.getOrderId());
        if (!CHANGEABLE_ORDER_STATUS.contains(order.getOrderStatus()))
        {
            throw new ServiceException("OS_ORDER_CHANGE_STATUS_INVALID: 只有已审核或执行中的订单才能发起变更");
        }
        List<OsOrderDetail> details = selectDetails(order.getId());
        List<OsOrderMaterial> materials = selectMaterials(order.getId());

        Map<String, Object> before = new LinkedHashMap<>();
        before.put("order", order);
        before.put("details", details);
        before.put("materials", materials);

        OsOrderChange change = new OsOrderChange();
        change.setChangeNo(nextChangeNo(order));
        change.setOrderId(order.getId());
        change.setChangeType(dto.getChangeType());
        change.setChangeReason(dto.getChangeReason());
        change.setBeforeSnapshot(JSON.toJSONString(before));
        change.setAfterSnapshot(JSON.toJSONString(dto.getLines()));
        change.setAuditStatus(STATUS_DRAFT);
        change.setCreateBy(operator);
        change.setUpdateBy(operator);
        changeMapper.insert(change);
        return change.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveChange(Long id, String operator)
    {
        OsOrderChange change = lockChange(id);
        assertDraftChange(change);
        OsOrder order = lockOrder(change.getOrderId());
        if (!CHANGEABLE_ORDER_STATUS.contains(order.getOrderStatus()))
        {
            throw new ServiceException("OS_ORDER_CHANGE_ORDER_STATUS_INVALID: 订单当前状态不允许变更审批");
        }
        List<OsChangeLineDTO> lines = parseLines(change.getAfterSnapshot());
        if (lines.isEmpty())
        {
            throw new ServiceException("OS_ORDER_CHANGE_LINES_EMPTY: 变更快照没有可回写的明细行");
        }

        List<OsOrderDetail> details = selectDetails(order.getId());
        Map<Long, OsOrderDetail> detailById = new HashMap<>();
        for (OsOrderDetail detail : details)
        {
            detailById.put(detail.getId(), detail);
        }
        List<OsOrderMaterial> materials = selectMaterials(order.getId());
        Map<Long, OsOrderMaterial> materialById = new HashMap<>();
        for (OsOrderMaterial material : materials)
        {
            materialById.put(material.getId(), material);
        }

        Set<Long> changedDetailIds = new HashSet<>();
        Set<Long> changedMaterialIds = new HashSet<>();
        // spec §5.7.3：变更后计划量不得低于已收货+在途（草稿收货量），在订单行锁内读取无竞态
        Map<Long, BigDecimal> inTransitByDetail = sumDraftReceiptQty(order.getId());
        for (OsChangeLineDTO line : lines)
        {
            applyLine(order, line, detailById, materialById, inTransitByDetail,
                    changedDetailIds, changedMaterialIds);
        }
        if (changedDetailIds.isEmpty())
        {
            throw new ServiceException("OS_ORDER_CHANGE_LINES_EMPTY: 变更快照没有匹配到订单明细行");
        }
        recalcMaterialPlanQty(details, materials, changedDetailIds, changedMaterialIds);

        OutsourceOrderRules.recalc(order, details);
        for (Long detailId : changedDetailIds)
        {
            OsOrderDetail detail = detailById.get(detailId);
            OsOrderDetail update = new OsOrderDetail();
            update.setId(detail.getId());
            update.setPlanQty(detail.getPlanQty());
            update.setUnitPrice(detail.getUnitPrice());
            update.setExpectedDate(detail.getExpectedDate());
            update.setAmount(detail.getAmount());
            update.setUntaxedAmount(detail.getUntaxedAmount());
            update.setUpdateBy(operator);
            detailMapper.updateById(update);
        }
        for (Long materialId : changedMaterialIds)
        {
            OsOrderMaterial material = materialById.get(materialId);
            OsOrderMaterial update = new OsOrderMaterial();
            update.setId(material.getId());
            update.setPerQty(material.getPerQty());
            update.setLossRate(material.getLossRate());
            update.setPlanQty(material.getPlanQty());
            update.setUpdateBy(operator);
            materialMapper.updateById(update);
        }
        OsOrder orderUpdate = new OsOrder();
        orderUpdate.setId(order.getId());
        orderUpdate.setTotalAmount(order.getTotalAmount());
        orderUpdate.setUntaxedAmount(order.getUntaxedAmount());
        orderUpdate.setUpdateBy(operator);
        orderMapper.updateById(orderUpdate);

        OsOrderChange changeUpdate = new OsOrderChange();
        changeUpdate.setId(change.getId());
        changeUpdate.setAuditStatus(STATUS_APPROVED);
        changeUpdate.setAuditBy(operator);
        changeUpdate.setAuditTime(new Date());
        changeUpdate.setUpdateBy(operator);
        changeMapper.updateById(changeUpdate);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectChange(Long id, String operator)
    {
        OsOrderChange change = lockChange(id);
        assertDraftChange(change);
        OsOrderChange update = new OsOrderChange();
        update.setId(change.getId());
        update.setAuditStatus(STATUS_REJECTED);
        update.setAuditBy(operator);
        update.setAuditTime(new Date());
        update.setUpdateBy(operator);
        changeMapper.updateById(update);
    }

    private void validateCreate(OsOrderChangeSaveDTO dto)
    {
        if (dto == null || dto.getOrderId() == null)
        {
            throw new ServiceException("OS_ORDER_CHANGE_REQUIRED: 订单ID与变更内容不能为空");
        }
        if (!StringUtils.hasText(dto.getChangeType()) || !CHANGE_TYPES.contains(dto.getChangeType()))
        {
            throw new ServiceException("OS_ORDER_CHANGE_TYPE_INVALID: 变更类型只支持 QTY / DELIVERY / PRICE / MATERIAL / MIXED");
        }
        if (dto.getLines() == null || dto.getLines().isEmpty())
        {
            throw new ServiceException("OS_ORDER_CHANGE_LINES_EMPTY: 变更明细不能为空");
        }
    }

    /**
     * 在途量：草稿收货单按订单明细汇总的收货数量（spec §5.7.3）。
     */
    private Map<Long, BigDecimal> sumDraftReceiptQty(Long orderId)
    {
        Map<Long, BigDecimal> result = new HashMap<>();
        List<OsReceipt> drafts = receiptMapper.selectList(new LambdaQueryWrapper<OsReceipt>()
                .eq(OsReceipt::getOrderId, orderId)
                .eq(OsReceipt::getReceiptStatus, DOC_DRAFT));
        if (drafts == null || drafts.isEmpty())
        {
            return result;
        }
        List<Long> receiptIds = new ArrayList<>(drafts.size());
        for (OsReceipt draft : drafts)
        {
            receiptIds.add(draft.getId());
        }
        List<OsReceiptDetail> rows = receiptDetailMapper.selectList(new LambdaQueryWrapper<OsReceiptDetail>()
                .in(OsReceiptDetail::getReceiptId, receiptIds));
        if (rows == null)
        {
            return result;
        }
        for (OsReceiptDetail row : rows)
        {
            result.merge(row.getOrderDetailId(), nz(row.getQty()), BigDecimal::add);
        }
        return result;
    }

    private String nextChangeNo(OsOrder order)
    {
        long existing = changeMapper.selectCount(new LambdaQueryWrapper<OsOrderChange>()
                .eq(OsOrderChange::getOrderId, order.getId()));
        return order.getOrderNo() + "-C" + String.format("%02d", existing + 1);
    }

    private List<OsChangeLineDTO> parseLines(String afterSnapshot)
    {
        if (afterSnapshot == null || afterSnapshot.isEmpty())
        {
            return new ArrayList<>();
        }
        List<OsChangeLineDTO> lines = JSON.parseArray(afterSnapshot, OsChangeLineDTO.class);
        return lines == null ? new ArrayList<>() : lines;
    }

    private void applyLine(OsOrder order, OsChangeLineDTO line, Map<Long, OsOrderDetail> detailById,
            Map<Long, OsOrderMaterial> materialById, Map<Long, BigDecimal> inTransitByDetail,
            Set<Long> changedDetailIds, Set<Long> changedMaterialIds)
    {
        if (line == null || line.getOrderDetailId() == null)
        {
            throw new ServiceException("OS_ORDER_CHANGE_LINE_INVALID: 变更行必须指定订单明细行ID");
        }
        OsOrderDetail detail = detailById.get(line.getOrderDetailId());
        if (detail == null)
        {
            throw new ServiceException("OS_ORDER_CHANGE_LINE_NOT_FOUND: 变更行不属于该订单：" + line.getOrderDetailId());
        }
        BigDecimal planQty = line.getPlanQty();
        if (planQty == null || planQty.signum() <= 0)
        {
            throw new ServiceException("OS_ORDER_CHANGE_QTY_INVALID: 变更后计划数量必须大于 0");
        }
        BigDecimal receivedQty = nz(detail.getReceivedQty());
        if (planQty.compareTo(receivedQty) < 0)
        {
            throw new ServiceException("OS_ORDER_CHANGE_QTY_BELOW_RECEIVED: 明细行 " + detail.getLineNo()
                    + " 变更后计划数量不能低于已收货量");
        }
        BigDecimal floor = receivedQty.add(nz(inTransitByDetail.get(detail.getId())));
        if (planQty.compareTo(floor) < 0)
        {
            throw new ServiceException("OS_ORDER_CHANGE_QTY_BELOW_IN_TRANSIT: 明细行 " + detail.getLineNo()
                    + " 变更后计划数量不能低于已收货+在途 " + floor.toPlainString());
        }
        BigDecimal unitPrice = line.getUnitPrice();
        if (unitPrice == null || unitPrice.signum() < 0)
        {
            throw new ServiceException("OS_ORDER_CHANGE_PRICE_INVALID: 变更后单价不能为负");
        }
        if (line.getExpectedDate() != null && line.getExpectedDate().isBefore(LocalDate.now()))
        {
            throw new ServiceException("OS_ORDER_CHANGE_DATE_PAST: 明细行 " + detail.getLineNo()
                    + " 变更后交期不能早于今天");
        }
        detail.setPlanQty(planQty);
        detail.setUnitPrice(unitPrice);
        if (line.getExpectedDate() != null)
        {
            detail.setExpectedDate(line.getExpectedDate());
        }
        changedDetailIds.add(detail.getId());

        if (line.getMaterials() == null)
        {
            return;
        }
        for (OsOrderMaterialSaveDTO materialDto : line.getMaterials())
        {
            if (materialDto == null || materialDto.getId() == null)
            {
                throw new ServiceException("OS_ORDER_CHANGE_MATERIAL_INVALID: 用料调整行必须指定用料行ID");
            }
            OsOrderMaterial material = materialById.get(materialDto.getId());
            if (material == null || !detail.getId().equals(material.getOrderDetailId()))
            {
                throw new ServiceException("OS_ORDER_CHANGE_MATERIAL_NOT_FOUND: 用料行不属于明细 "
                        + detail.getLineNo() + "：" + materialDto.getId());
            }
            if (materialDto.getPerQty() != null)
            {
                if (materialDto.getPerQty().signum() < 0)
                {
                    throw new ServiceException("OS_ORDER_CHANGE_MATERIAL_INVALID: 单件用量不能为负");
                }
                material.setPerQty(materialDto.getPerQty());
            }
            if (materialDto.getLossRate() != null)
            {
                if (materialDto.getLossRate().signum() < 0)
                {
                    throw new ServiceException("OS_ORDER_CHANGE_MATERIAL_INVALID: 损耗率不能为负");
                }
                material.setLossRate(materialDto.getLossRate());
            }
            changedMaterialIds.add(material.getId());
        }
    }

    /**
     * 计划用量随明细计划量重算：受影响明细行下所有用料行都重算，
     * 未显式调整的用料行（参数/损耗未变）计划量同样会变，必须一并落库。
     */
    private void recalcMaterialPlanQty(List<OsOrderDetail> details, List<OsOrderMaterial> materials,
            Set<Long> changedDetailIds, Set<Long> changedMaterialIds)
    {
        Map<Long, OsOrderDetail> detailById = new HashMap<>();
        for (OsOrderDetail detail : details)
        {
            detailById.put(detail.getId(), detail);
        }
        for (OsOrderMaterial material : materials)
        {
            if (!changedDetailIds.contains(material.getOrderDetailId()))
            {
                continue;
            }
            OsOrderDetail detail = detailById.get(material.getOrderDetailId());
            material.setPlanQty(nz(detail.getPlanQty())
                    .multiply(nz(material.getPerQty()))
                    .multiply(BigDecimal.ONE.add(nz(material.getLossRate())))
                    .setScale(6, RoundingMode.HALF_UP));
            changedMaterialIds.add(material.getId());
        }
    }

    private void assertDraftChange(OsOrderChange change)
    {
        if (!STATUS_DRAFT.equals(change.getAuditStatus()))
        {
            throw new ServiceException("OS_ORDER_CHANGE_AUDIT_STATUS_INVALID: 只有草稿状态的变更单才能审批或驳回");
        }
    }

    private OsOrderChange lockChange(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("OS_ORDER_CHANGE_ID_REQUIRED: 变更单ID不能为空");
        }
        OsOrderChange change = changeMapper.selectByIdForUpdate(id);
        if (change == null)
        {
            throw new ServiceException("OS_ORDER_CHANGE_NOT_FOUND: 变更单不存在或已删除");
        }
        return change;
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

    private static BigDecimal nz(BigDecimal value)
    {
        return value == null ? ZERO : value;
    }
}
