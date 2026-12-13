package com.bory.purchase.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.purchase.domain.PurchaseApprovalRecord;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.domain.PurchaseRequisition;
import com.bory.purchase.domain.PurchaseRequisitionItem;
import com.bory.purchase.domain.dto.BatchDeleteResult;
import com.bory.purchase.domain.dto.PurchaseConvertDTO;
import com.bory.purchase.mapper.PurchaseApprovalRecordMapper;
import com.bory.purchase.mapper.PurchaseRequisitionItemMapper;
import com.bory.purchase.mapper.PurchaseRequisitionMapper;
import com.bory.purchase.service.IPurchaseOrderService;
import com.bory.purchase.service.IPurchaseRequisitionService;
import com.bory.purchase.service.support.PurchaseInfoFiller;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDeleteLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 采购申请 Service 实现
 * <p>
 * 一张申请可以分多次转单：每次只消化明细的剩余可转量（apply_qty - ordered_qty），
 * 全部消化完 pr_status 置 2（已转订单），否则置 1（部分转单）。转单只生成草稿订单，
 * 审批与收货走订单自己的状态机；已发生转单的申请不允许修改/删除，避免历史订单失去来源。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class PurchaseRequisitionServiceImpl implements IPurchaseRequisitionService
{
    /** 编码业务类型：采购申请（与 sys_number_rule.business_type 一致，不是 rule_code） */
    private static final String BUSINESS_TYPE_PR = "PURCHASE_REQUISITION";

    /** 审批状态：草稿 / 审批中 / 已通过 / 已驳回 */
    private static final String AUDIT_DRAFT = "0";

    private static final String AUDIT_APPROVING = "1";

    private static final String AUDIT_APPROVED = "2";

    private static final String AUDIT_REJECTED = "3";

    /** 审批留痕：单据类型与动作（字典 erp_purchase_approval_action） */
    private static final String DOC_TYPE_PR = "PR";

    private static final String ACTION_APPROVE = "APPROVE";

    private static final String ACTION_REJECT = "REJECT";

    private static final String ACTION_WITHDRAW = "WITHDRAW";

    private static final String ACTION_CLOSE = "CLOSE";

    /** 审批意见列宽（purchase_approval_record.opinion / *.audit_opinion 均为 varchar(500)） */
    private static final int OPINION_MAX_LEN = 500;

    /** 单据状态：待处理 / 部分转单 / 已转订单 / 已关闭 */
    private static final String PR_PENDING = "0";

    private static final String PR_PARTIAL = "1";

    private static final String PR_ORDERED = "2";

    private static final String PR_CLOSED = "3";

    /** 行状态：待转单 / 部分转单 / 已完成 / 已关闭 */
    private static final String LINE_PENDING = "0";

    private static final String LINE_PARTIAL = "1";

    private static final String LINE_DONE = "2";

    @Autowired
    private PurchaseRequisitionMapper purchaseRequisitionMapper;

    @Autowired
    private PurchaseRequisitionItemMapper purchaseRequisitionItemMapper;

    /** 审批留痕流水（只追加）：approve/reject/withdraw/close 每动作一条 */
    @Autowired
    private PurchaseApprovalRecordMapper approvalRecordMapper;

    @Autowired
    private IPurchaseOrderService purchaseOrderService;

    /** 统一业务编码引擎（替代旧编码中心 IBusinessCodeService） */
    @Autowired
    private BusinessNumberService businessNumberService;

    @Autowired
    private PurchaseInfoFiller infoFiller;

    @Autowired
    private ISysDeleteLogService deleteLogService;

    @Override
    public List<PurchaseRequisition> selectRequisitionList(PurchaseRequisition query)
    {
        return purchaseRequisitionMapper.selectList(buildQuery(query));
    }

    @Override
    public IPage<PurchaseRequisition> selectRequisitionPage(Page<PurchaseRequisition> page, PurchaseRequisition query)
    {
        return purchaseRequisitionMapper.selectPage(page, buildQuery(query));
    }

    /** 列表条件只此一份：分页与不分页必须同源 */
    private LambdaQueryWrapper<PurchaseRequisition> buildQuery(PurchaseRequisition query)
    {
        PurchaseRequisition q = query == null ? new PurchaseRequisition() : query;
        return new LambdaQueryWrapper<PurchaseRequisition>()
                .like(StringUtils.isNotEmpty(q.getPrNo()), PurchaseRequisition::getPrNo, q.getPrNo())
                .eq(StringUtils.isNotEmpty(q.getSourceType()), PurchaseRequisition::getSourceType, q.getSourceType())
                .eq(StringUtils.isNotEmpty(q.getAuditStatus()), PurchaseRequisition::getAuditStatus, q.getAuditStatus())
                .eq(StringUtils.isNotEmpty(q.getPrStatus()), PurchaseRequisition::getPrStatus, q.getPrStatus())
                .eq(q.getReqDeptId() != null, PurchaseRequisition::getReqDeptId, q.getReqDeptId())
                .orderByDesc(PurchaseRequisition::getGmtCreate)
                .orderByDesc(PurchaseRequisition::getId);
    }

    @Override
    public PurchaseRequisition selectRequisitionById(Long id)
    {
        PurchaseRequisition requisition = purchaseRequisitionMapper.selectById(id);
        if (requisition == null)
        {
            throw new ServiceException("采购申请不存在或已删除");
        }
        List<PurchaseRequisitionItem> items = selectItems(id);
        infoFiller.fillRequisitionItems(items);
        requisition.setItems(items);
        return requisition;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertRequisition(PurchaseRequisition requisition)
    {
        if (requisition == null)
        {
            throw new ServiceException("采购申请数据不能为空");
        }
        List<PurchaseRequisitionItem> items = normalizeItems(requisition);

        requisition.setAuditStatus(AUDIT_DRAFT);
        requisition.setPrStatus(PR_PENDING);
        if (StringUtils.isEmpty(requisition.getSourceType()))
        {
            requisition.setSourceType("1");
        }
        if (requisition.getApplyDate() == null)
        {
            requisition.setApplyDate(LocalDate.now());
        }
        if (requisition.getApplicantUserId() == null)
        {
            // 申请人缺省取当前登录用户：列表要能追溯「谁提的需求」
            requisition.setApplicantUserId(SecurityUtils.getUserId());
        }
        // 主键由服务端预生成（忽略前端入参）：编码日志可用 business_id 反查申请单
        requisition.setId(IdWorker.getId());
        // 取号：与本次保存同事务（REQUIRED），申请插入失败时流水一并回滚；紧贴 insert 缩短行锁持有
        requisition.setPrNo(businessNumberService.generate(BUSINESS_TYPE_PR, buildNumberContext(requisition),
                requisition.getId()));
        purchaseRequisitionMapper.insert(requisition);

        for (PurchaseRequisitionItem item : items)
        {
            item.setId(null);
            item.setPrId(requisition.getId());
            item.setOrderedQty(BigDecimal.ZERO);
            item.setLineStatus(LINE_PENDING);
            purchaseRequisitionItemMapper.insert(item);
        }
        return 1;
    }

    /**
     * 组装编码上下文：只放「字段目录内 + 规则真正会用到」的字段。
     * <p>
     * sourceType（1=手工申请、2=BOM需求试算、3=补货预警、4=MRP运算）属于通用字段，
     * V1 规则未引用；日后要让 MRP 下推申请走独立单号，只需在规则里加条件，无需改动本方法。
     * </p>
     */
    private Map<String, Object> buildNumberContext(PurchaseRequisition requisition)
    {
        Map<String, Object> context = new HashMap<>(4);
        context.put("sourceType", requisition.getSourceType());
        return context;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateRequisition(PurchaseRequisition requisition)
    {
        if (requisition == null || requisition.getId() == null)
        {
            throw new ServiceException("采购申请ID不能为空");
        }
        PurchaseRequisition existing = purchaseRequisitionMapper.selectByIdForUpdate(requisition.getId());
        if (existing == null)
        {
            throw new ServiceException("采购申请不存在或已删除");
        }
        if (!AUDIT_DRAFT.equals(existing.getAuditStatus()) && !AUDIT_REJECTED.equals(existing.getAuditStatus()))
        {
            throw new ServiceException("仅草稿或已驳回状态的采购申请允许修改");
        }
        assertNotConverted(existing, "修改");

        List<PurchaseRequisitionItem> items = normalizeItems(requisition);

        // 单号与两个状态位不接受前端改写：单号已用于追溯，状态由审批/转单推进；
        // 审批快照三字段同样以库内为准，防止表单回填伪造审批人
        requisition.setPrNo(existing.getPrNo());
        requisition.setAuditStatus(existing.getAuditStatus());
        requisition.setPrStatus(existing.getPrStatus());
        requisition.setApprovedBy(existing.getApprovedBy());
        requisition.setApprovedTime(existing.getApprovedTime());
        requisition.setAuditOpinion(existing.getAuditOpinion());
        if (requisition.getApplicantUserId() == null)
        {
            requisition.setApplicantUserId(existing.getApplicantUserId());
        }
        purchaseRequisitionMapper.updateById(requisition);

        // 明细整体替换：申请明细没有下游只读依赖（订单行存的是 pr_item_id 用于追溯，
        // 已转单的申请在上一行已被拒绝修改，因此这里不会破坏历史关联）
        purchaseRequisitionItemMapper.delete(new LambdaQueryWrapper<PurchaseRequisitionItem>()
                .eq(PurchaseRequisitionItem::getPrId, requisition.getId()));
        for (PurchaseRequisitionItem item : items)
        {
            item.setId(null);
            item.setPrId(requisition.getId());
            item.setOrderedQty(BigDecimal.ZERO);
            item.setLineStatus(LINE_PENDING);
            purchaseRequisitionItemMapper.insert(item);
        }
        return 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BatchDeleteResult deleteRequisitionByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("采购申请ID不能为空");
        }
        List<Long> deletedIds = new ArrayList<>();
        List<Long> skippedIds = new ArrayList<>();
        for (Long id : ids)
        {
            PurchaseRequisition requisition = purchaseRequisitionMapper.selectByIdForUpdate(id);
            if (requisition == null)
            {
                skippedIds.add(id);
                continue;
            }
            if (!AUDIT_DRAFT.equals(requisition.getAuditStatus()) && !AUDIT_REJECTED.equals(requisition.getAuditStatus()))
            {
                throw new ServiceException(String.format("采购申请【%s】不是草稿/已驳回状态，不允许删除", requisition.getPrNo()));
            }
            assertNotConverted(requisition, "删除");
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("id", requisition.getId());
            snapshot.put("prNo", requisition.getPrNo());
            snapshot.put("reqDeptId", requisition.getReqDeptId());
            snapshot.put("applicantUserId", requisition.getApplicantUserId());
            snapshot.put("auditStatus", requisition.getAuditStatus());
            snapshot.put("prStatus", requisition.getPrStatus());
            deleteLogService.record("ERP", "PURCHASE_REQUISITION", requisition.getId(), requisition.getPrNo(),
                    snapshot, null, null);
            purchaseRequisitionItemMapper.delete(new LambdaQueryWrapper<PurchaseRequisitionItem>()
                    .eq(PurchaseRequisitionItem::getPrId, id));
            purchaseRequisitionMapper.deleteById(id);
            deletedIds.add(id);
        }
        return new BatchDeleteResult(deletedIds, skippedIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int approveRequisition(Long id, String opinion, String operator)
    {
        // 状态迁移先锁单再判状态（当前读）：并发审批/删除/转单在同一申请上串行
        PurchaseRequisition requisition = purchaseRequisitionMapper.selectByIdForUpdate(id);
        if (requisition == null)
        {
            throw new ServiceException("采购申请不存在或已删除");
        }
        if (AUDIT_APPROVED.equals(requisition.getAuditStatus()))
        {
            return 1;
        }
        if (!AUDIT_DRAFT.equals(requisition.getAuditStatus()) && !AUDIT_REJECTED.equals(requisition.getAuditStatus()))
        {
            throw new ServiceException("仅草稿或已驳回状态的采购申请允许审批通过");
        }
        if (selectItems(id).isEmpty())
        {
            throw new ServiceException("采购申请没有明细，不能审批通过");
        }
        PurchaseRequisition update = new PurchaseRequisition();
        update.setId(id);
        update.setAuditStatus(AUDIT_APPROVED);
        // 审批人/时间/意见与状态同一条 UPDATE 落库，避免出现「通过了但查不到谁批的」
        update.setApprovedBy(operator);
        update.setApprovedTime(LocalDateTime.now());
        update.setAuditOpinion(truncateOpinion(
                StringUtils.isNotEmpty(opinion) ? opinion : "审批通过，可转采购订单"));
        int rows = purchaseRequisitionMapper.updateById(update);
        writeRecord(requisition, ACTION_APPROVE, requisition.getAuditStatus(), AUDIT_APPROVED, operator,
                update.getAuditOpinion());
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int rejectRequisition(Long id, String opinion, String operator)
    {
        // 与审批共用同一把申请头行锁：驳回与并发的审批/转单互斥
        PurchaseRequisition requisition = purchaseRequisitionMapper.selectByIdForUpdate(id);
        if (requisition == null)
        {
            throw new ServiceException("采购申请不存在或已删除");
        }
        if (AUDIT_REJECTED.equals(requisition.getAuditStatus()))
        {
            return 1;
        }
        if (!AUDIT_DRAFT.equals(requisition.getAuditStatus()) && !AUDIT_APPROVING.equals(requisition.getAuditStatus()))
        {
            throw new ServiceException("仅草稿/审批中状态的采购申请允许驳回，已通过请先撤销审批");
        }
        // 「已驳回」必须能回答为什么被驳回：意见为空直接拒绝，不补默认文案
        if (StringUtils.isEmpty(opinion))
        {
            throw new ServiceException("驳回采购申请必须填写审批意见");
        }
        PurchaseRequisition update = new PurchaseRequisition();
        update.setId(id);
        update.setAuditStatus(AUDIT_REJECTED);
        update.setAuditOpinion(truncateOpinion(opinion));
        int rows = purchaseRequisitionMapper.updateById(update);
        writeRecord(requisition, ACTION_REJECT, requisition.getAuditStatus(), AUDIT_REJECTED, operator,
                update.getAuditOpinion());
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int withdrawRequisition(Long id, String opinion, String operator)
    {
        PurchaseRequisition requisition = purchaseRequisitionMapper.selectByIdForUpdate(id);
        if (requisition == null)
        {
            throw new ServiceException("采购申请不存在或已删除");
        }
        if (AUDIT_DRAFT.equals(requisition.getAuditStatus()))
        {
            return 1;
        }
        if (!AUDIT_APPROVED.equals(requisition.getAuditStatus()))
        {
            throw new ServiceException("仅已通过的采购申请允许撤销审批");
        }
        if (PR_CLOSED.equals(requisition.getPrStatus()))
        {
            throw new ServiceException("采购申请已关闭，不允许撤销审批，请保持现状留痕");
        }
        // 已产生下游订单的申请不能无痕撤回：转过单（哪怕部分）就保留审批事实
        assertNotConverted(requisition, "撤销审批");
        String withdrawOpinion = StringUtils.isNotEmpty(opinion) ? opinion : "撤销审批，申请回到草稿";
        // 撤销要清空审批人/时间快照，updateById 不写 null，这里按列显式置空；
        // 全程持申请头行锁（当前读后更新），与审批/转单同一把锁
        purchaseRequisitionMapper.update(null, new LambdaUpdateWrapper<PurchaseRequisition>()
                .eq(PurchaseRequisition::getId, id)
                .set(PurchaseRequisition::getAuditStatus, AUDIT_DRAFT)
                .set(PurchaseRequisition::getApprovedBy, null)
                .set(PurchaseRequisition::getApprovedTime, null)
                .set(PurchaseRequisition::getAuditOpinion, truncateOpinion(withdrawOpinion))
                .set(PurchaseRequisition::getUpdateBy, operator));
        writeRecord(requisition, ACTION_WITHDRAW, AUDIT_APPROVED, AUDIT_DRAFT, operator, withdrawOpinion);
        return 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int closeRequisition(Long id, String reason, String operator)
    {
        PurchaseRequisition requisition = purchaseRequisitionMapper.selectByIdForUpdate(id);
        if (requisition == null)
        {
            throw new ServiceException("采购申请不存在或已删除");
        }
        if (PR_CLOSED.equals(requisition.getPrStatus()))
        {
            return 1;
        }
        // 关闭语义 = 终止未消化完的需求（审批后取消）：仅已通过且未转完（待处理/部分转单）允许
        if (!AUDIT_APPROVED.equals(requisition.getAuditStatus()))
        {
            throw new ServiceException("仅已通过的采购申请允许关闭，草稿/已驳回请修改或删除");
        }
        if (PR_ORDERED.equals(requisition.getPrStatus()))
        {
            throw new ServiceException("采购申请已全部转订单，无需关闭");
        }
        String closeReason = StringUtils.isNotEmpty(reason) ? reason : "关闭采购申请";
        PurchaseRequisition update = new PurchaseRequisition();
        update.setId(id);
        update.setPrStatus(PR_CLOSED);
        int rows = purchaseRequisitionMapper.updateById(update);
        // 留痕记单据状态维度（from pr_status → 3），与审批流水同表可查
        writeRecord(requisition, ACTION_CLOSE, requisition.getPrStatus(), PR_CLOSED, operator, closeReason);
        return rows;
    }

    @Override
    public List<PurchaseApprovalRecord> selectApprovalRecords(Long prId)
    {
        return approvalRecordMapper.selectList(new LambdaQueryWrapper<PurchaseApprovalRecord>()
                .eq(PurchaseApprovalRecord::getDocType, DOC_TYPE_PR)
                .eq(PurchaseApprovalRecord::getDocId, prId)
                .orderByDesc(PurchaseApprovalRecord::getActionTime)
                .orderByDesc(PurchaseApprovalRecord::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long convertToOrder(PurchaseConvertDTO dto)
    {
        if (dto == null || dto.getPrId() == null)
        {
            throw new ServiceException("采购申请ID不能为空");
        }
        if (dto.getSupplierId() == null)
        {
            throw new ServiceException("转单供应商不能为空");
        }
        // 转单先锁申请头：并发转单/审批/删除在同一申请上串行，
        // 剩余可转量按锁后快照消化，杜绝双人同时转单各生成一张订单
        PurchaseRequisition requisition = purchaseRequisitionMapper.selectByIdForUpdate(dto.getPrId());
        if (requisition == null)
        {
            throw new ServiceException("采购申请不存在或已删除");
        }
        if (!AUDIT_APPROVED.equals(requisition.getAuditStatus()))
        {
            throw new ServiceException("采购申请未审批通过，不能转采购订单");
        }
        if (PR_CLOSED.equals(requisition.getPrStatus()))
        {
            throw new ServiceException("采购申请已关闭，不能转采购订单");
        }

        List<PurchaseRequisitionItem> items = selectItems(dto.getPrId());
        if (items.isEmpty())
        {
            throw new ServiceException("采购申请没有明细，不能转采购订单");
        }
        Map<Long, PurchaseRequisitionItem> itemMap = new HashMap<>(items.size());
        for (PurchaseRequisitionItem item : items)
        {
            itemMap.put(item.getId(), item);
        }

        // 组转单行：dto.items 为空按剩余量整单转，否则只转指定行并校验归属与剩余量
        List<ConvertLine> lines = new ArrayList<>();
        if (dto.getItems() == null || dto.getItems().isEmpty())
        {
            for (PurchaseRequisitionItem item : items)
            {
                BigDecimal remain = remain(item);
                if (remain.signum() > 0)
                {
                    lines.add(new ConvertLine(item, remain));
                }
            }
            if (lines.isEmpty())
            {
                throw new ServiceException("采购申请没有剩余可转数量");
            }
        }
        else
        {
            Set<Long> seen = new HashSet<>();
            for (PurchaseConvertDTO.Line line : dto.getItems())
            {
                if (line == null || line.getPrItemId() == null)
                {
                    throw new ServiceException("转单明细ID不能为空");
                }
                PurchaseRequisitionItem item = itemMap.get(line.getPrItemId());
                if (item == null)
                {
                    throw new ServiceException(String.format("转单明细【%s】不属于该采购申请", line.getPrItemId()));
                }
                if (!seen.add(item.getId()))
                {
                    throw new ServiceException(String.format("转单明细（行号 %d）重复提交", item.getLineNo()));
                }
                BigDecimal qty = nvl(line.getQty());
                BigDecimal remain = remain(item);
                if (qty.signum() <= 0)
                {
                    throw new ServiceException(String.format("转单明细（行号 %d）数量必须大于 0", item.getLineNo()));
                }
                if (qty.compareTo(remain) > 0)
                {
                    throw new ServiceException(String.format("转单明细（行号 %d）数量超过剩余可转量", item.getLineNo()));
                }
                lines.add(new ConvertLine(item, qty));
            }
            if (lines.isEmpty())
            {
                throw new ServiceException("没有可转单的明细");
            }
        }

        LocalDate deliveryDate = dto.getDeliveryDate() != null ? dto.getDeliveryDate() : requisition.getRequiredDate();
        PurchaseOrder order = new PurchaseOrder();
        order.setSupplierId(dto.getSupplierId());
        order.setOrderDate(LocalDate.now());
        order.setDeliveryDate(deliveryDate != null ? deliveryDate : LocalDate.now());
        order.setRemark(StringUtils.isNotEmpty(dto.getRemark())
                ? dto.getRemark()
                : String.format("由采购申请【%s】转单", requisition.getPrNo()));
        List<PurchaseOrderItem> orderItems = new ArrayList<>(lines.size());
        int lineNo = 10;
        for (ConvertLine line : lines)
        {
            PurchaseRequisitionItem prItem = line.item();
            PurchaseOrderItem orderItem = new PurchaseOrderItem();
            orderItem.setPrItemId(prItem.getId());
            orderItem.setLineNo(lineNo);
            orderItem.setMaterialId(prItem.getMaterialId());
            orderItem.setUnitId(prItem.getUnitId());
            orderItem.setOrderQty(line.qty());
            orderItem.setUnitPrice(nvl(prItem.getEstimatedPrice()));
            orderItem.setDeliveryDate(prItem.getRequiredDate() != null ? prItem.getRequiredDate() : deliveryDate);
            orderItems.add(orderItem);
            lineNo += 10;
        }
        order.setItems(orderItems);

        // 订单服务负责发号、金额重算与落库；这里只拿到新订单ID
        Long poId = purchaseOrderService.createOrder(order);

        // 回写申请明细的已转数量与行状态
        for (ConvertLine line : lines)
        {
            PurchaseRequisitionItem prItem = line.item();
            BigDecimal ordered = nvl(prItem.getOrderedQty()).add(line.qty());
            PurchaseRequisitionItem updateItem = new PurchaseRequisitionItem();
            updateItem.setId(prItem.getId());
            updateItem.setOrderedQty(ordered);
            updateItem.setLineStatus(ordered.compareTo(nvl(prItem.getApplyQty())) >= 0 ? LINE_DONE : LINE_PARTIAL);
            purchaseRequisitionItemMapper.updateById(updateItem);
        }
        refreshRequisitionStatus(dto.getPrId());
        return poId;
    }

    /**
     * 按明细回落申请单状态：全部行转完=已转订单，存在转单=部分转单，否则待处理
     */
    private void refreshRequisitionStatus(Long prId)
    {
        List<PurchaseRequisitionItem> items = selectItems(prId);
        boolean allDone = !items.isEmpty() && items.stream()
                .allMatch(item -> nvl(item.getOrderedQty()).compareTo(nvl(item.getApplyQty())) >= 0);
        boolean anyOrdered = items.stream().anyMatch(item -> nvl(item.getOrderedQty()).signum() > 0);

        PurchaseRequisition update = new PurchaseRequisition();
        update.setId(prId);
        update.setPrStatus(allDone ? PR_ORDERED : (anyOrdered ? PR_PARTIAL : PR_PENDING));
        purchaseRequisitionMapper.updateById(update);
    }

    /**
     * 明细统一校验与行号归一：行号按 10 递增，物料与单位必填，数量必须大于 0
     */
    private List<PurchaseRequisitionItem> normalizeItems(PurchaseRequisition requisition)
    {
        List<PurchaseRequisitionItem> items = requisition.getItems();
        if (items == null || items.isEmpty())
        {
            throw new ServiceException("采购申请至少需要一条明细");
        }
        if (requisition.getApplyDate() == null)
        {
            requisition.setApplyDate(LocalDate.now());
        }
        if (requisition.getRequiredDate() == null)
        {
            requisition.setRequiredDate(requisition.getApplyDate());
        }
        for (int i = 0; i < items.size(); i++)
        {
            PurchaseRequisitionItem item = items.get(i);
            if (item == null || item.getMaterialId() == null)
            {
                throw new ServiceException(String.format("第 %d 行物料不能为空", i + 1));
            }
            if (item.getUnitId() == null)
            {
                throw new ServiceException(String.format("第 %d 行计量单位不能为空", i + 1));
            }
            if (nvl(item.getApplyQty()).signum() <= 0)
            {
                throw new ServiceException(String.format("第 %d 行申请数量必须大于 0", i + 1));
            }
            item.setLineNo((i + 1) * 10);
            if (item.getRequiredDate() == null)
            {
                item.setRequiredDate(requisition.getRequiredDate());
            }
        }
        return items;
    }

    /**
     * 已发生转单的申请不允许修改/删除：否则明细被替换后，历史订单的 pr_item_id 会指向不存在或语义已变的行
     */
    private void assertNotConverted(PurchaseRequisition requisition, String action)
    {
        List<PurchaseRequisitionItem> items = selectItems(requisition.getId());
        boolean converted = items.stream().anyMatch(item -> nvl(item.getOrderedQty()).signum() > 0);
        if (converted)
        {
            throw new ServiceException(String.format("采购申请【%s】已发生转单，不允许%s", requisition.getPrNo(), action));
        }
    }

    private List<PurchaseRequisitionItem> selectItems(Long prId)
    {
        return purchaseRequisitionItemMapper.selectList(new LambdaQueryWrapper<PurchaseRequisitionItem>()
                .eq(PurchaseRequisitionItem::getPrId, prId)
                .orderByAsc(PurchaseRequisitionItem::getLineNo)
                .orderByAsc(PurchaseRequisitionItem::getId));
    }

    private BigDecimal remain(PurchaseRequisitionItem item)
    {
        return nvl(item.getApplyQty()).subtract(nvl(item.getOrderedQty()));
    }

    /**
     * 写一条审批留痕（惯例对齐合约变更流水 AgreementChange：只追加、不改写）
     */
    private void writeRecord(PurchaseRequisition requisition, String action, String from, String to,
            String operator, String opinion)
    {
        PurchaseApprovalRecord record = new PurchaseApprovalRecord();
        record.setDocType(DOC_TYPE_PR);
        record.setDocId(requisition.getId());
        record.setDocNo(requisition.getPrNo());
        record.setAction(action);
        record.setFromStatus(from);
        record.setToStatus(to);
        record.setOperatorName(operator);
        record.setOpinion(truncateOpinion(opinion));
        record.setActionTime(LocalDateTime.now());
        approvalRecordMapper.insert(record);
    }

    /** 意见按列宽截断：留痕不能因超长意见把状态迁移事务带崩 */
    private String truncateOpinion(String opinion)
    {
        if (opinion == null || opinion.length() <= OPINION_MAX_LEN)
        {
            return opinion;
        }
        return opinion.substring(0, OPINION_MAX_LEN);
    }

    private BigDecimal nvl(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO : value;
    }

    /** 转单行：申请明细 + 本次转单数量 */
    private record ConvertLine(PurchaseRequisitionItem item, BigDecimal qty)
    {
    }
}
