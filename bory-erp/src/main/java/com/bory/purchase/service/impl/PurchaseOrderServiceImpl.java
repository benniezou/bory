package com.bory.purchase.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.purchase.domain.PurchaseApprovalRecord;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderChange;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.domain.PurchaseReceipt;
import com.bory.purchase.domain.dto.BatchDeleteResult;
import com.bory.purchase.domain.dto.PurchaseOrderChangeDTO;
import com.bory.purchase.domain.vo.PurchaseOrderOptionVO;
import com.bory.purchase.mapper.PurchaseApprovalRecordMapper;
import com.bory.purchase.mapper.PurchaseOrderChangeMapper;
import com.bory.purchase.mapper.PurchaseOrderItemMapper;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import com.bory.purchase.mapper.PurchaseReceiptMapper;
import com.bory.purchase.service.IPurchaseOrderService;
import com.bory.purchase.service.support.PurchaseInfoFiller;
import com.bory.scm.supplier.control.ScmSupplierControlBizType;
import com.bory.scm.supplier.control.support.ScmSupplierControlModeSupport;
import com.bory.scm.supplier.control.service.IScmSupplierControlGuard;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.service.ISupplierService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IDeleteLogService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * 采购订单 Service 实现
 * <p>
 * 金额口径：行含税金额 = 数量 × 含税单价，行不含税金额 = 含税金额 ÷ (1 + 税率/100)，
 * 行税额为两者之差（差减法，保证三者和恒等于含税金额，不会因四舍五入各算一遍而差一分）。
 * 执行状态不接受前端入参：新增固定 0（待执行），之后只由收货确认/作废经
 * {@link #refreshExecutionStatus(Long)} 重算。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class PurchaseOrderServiceImpl implements IPurchaseOrderService
{
    /** 编码业务类型：采购订单（与 sys_number_rule.business_type 一致，不是 rule_code） */
    private static final String BUSINESS_TYPE_PO = "PURCHASE_ORDER";

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private static final BigDecimal DEFAULT_TAX_RATE = new BigDecimal("13.00");

    private static final String DEFAULT_CURRENCY = "CNY";

    private static final int DEFAULT_PAYMENT_DAYS = 30;

    /** 审批状态：草稿 / 审批中 / 已生效 / 已驳回 */
    private static final String AUDIT_DRAFT = "0";

    private static final String AUDIT_APPROVING = "1";

    private static final String AUDIT_APPROVED = "2";

    private static final String AUDIT_REJECTED = "3";

    /** 审批留痕：单据类型与动作（字典 erp_purchase_approval_action） */
    private static final String DOC_TYPE_PO = "PO";

    private static final String ACTION_APPROVE = "APPROVE";

    private static final String ACTION_REJECT = "REJECT";

    private static final String ACTION_WITHDRAW = "WITHDRAW";

    private static final String ACTION_CLOSE = "CLOSE";

    /** 审批意见列宽（purchase_approval_record.opinion / *.audit_opinion 均为 varchar(500)） */
    private static final int OPINION_MAX_LEN = 500;

    /** 执行状态：待执行 / 部分到货 / 已完成 / 已关闭 */
    private static final String PO_WAITING = "0";

    private static final String PO_PARTIAL = "1";

    private static final String PO_DONE = "2";

    private static final String PO_CLOSED = "3";

    /** 物料状态：正常（停用/淘汰物料不允许采购） */
    private static final String MATERIAL_NORMAL = "0";

    /** 供应商状态：启用（停用供应商不允许采购） */
    private static final String SUPPLIER_ENABLED = "0";

    /** 行状态：待到货 / 部分到货 / 已完成 / 已关闭 */
    private static final String LINE_WAITING = "0";

    private static final String LINE_PARTIAL = "1";

    private static final String LINE_DONE = "2";

    private static final String LINE_CLOSED = "3";

    /** 选择器最多返回条数 */
    private static final int OPTION_LIMIT = 50;

    /** 变更类型白名单（字典 erp_purchase_order_change_type） */
    private static final Set<String> CHANGE_TYPES = Set.of("QTY", "DELIVERY", "PRICE", "ITEMS", "MIXED");

    /** 变更原因列宽（purchase_order_change.change_reason 为 varchar(500)） */
    private static final int CHANGE_REASON_MAX_LEN = 500;

    private static final Logger log = LoggerFactory.getLogger(PurchaseOrderServiceImpl.class);

    /** 非 Spring 上下文（如单测直接 new）无注入时的快照序列化兜底 */
    private static final ObjectMapper DEFAULT_MAPPER = new ObjectMapper();

    @Autowired
    private PurchaseOrderMapper purchaseOrderMapper;

    @Autowired
    private PurchaseOrderItemMapper purchaseOrderItemMapper;

    @Autowired
    private PurchaseReceiptMapper purchaseReceiptMapper;

    /** 审批留痕流水（只追加）：approve/reject/withdraw/close 每动作一条 */
    @Autowired
    private PurchaseApprovalRecordMapper approvalRecordMapper;

    /** 统一业务编码引擎（替代旧编码中心 IBusinessCodeService） */
    @Autowired
    private BusinessNumberService businessNumberService;

    @Autowired
    private PurchaseInfoFiller infoFiller;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private ISupplierService supplierService;

    @Autowired
    private IScmSupplierControlGuard supplierControlGuard;

    @Autowired
    private ScmSupplierControlModeSupport controlModeSupport;

    @Autowired
    private IDeleteLogService deleteLogService;

    /** 采购订单变更单（已审批订单的合法变更通道，只追加审批状态不物理删除） */
    @Autowired
    private PurchaseOrderChangeMapper changeMapper;

    /** 变更前后快照 JSON 序列化/反序列化（before_data/after_data） */
    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public List<PurchaseOrder> selectOrderList(PurchaseOrder query)
    {
        return purchaseOrderMapper.selectList(buildQuery(query));
    }

    @Override
    public IPage<PurchaseOrder> selectOrderPage(Page<PurchaseOrder> page, PurchaseOrder query)
    {
        IPage<PurchaseOrder> result = purchaseOrderMapper.selectPage(page, buildQuery(query));
        infoFiller.fillOrders(result.getRecords());
        return result;
    }

    /** 列表条件只此一份：分页与不分页必须同源，避免导出与页面看到不同集合 */
    private LambdaQueryWrapper<PurchaseOrder> buildQuery(PurchaseOrder query)
    {
        PurchaseOrder q = query == null ? new PurchaseOrder() : query;
        return new LambdaQueryWrapper<PurchaseOrder>()
                .like(StringUtils.isNotEmpty(q.getPoNo()), PurchaseOrder::getPoNo, q.getPoNo())
                .eq(q.getSupplierId() != null, PurchaseOrder::getSupplierId, q.getSupplierId())
                .eq(StringUtils.isNotEmpty(q.getAuditStatus()), PurchaseOrder::getAuditStatus, q.getAuditStatus())
                .eq(StringUtils.isNotEmpty(q.getPoStatus()), PurchaseOrder::getPoStatus, q.getPoStatus())
                .orderByDesc(PurchaseOrder::getGmtCreate)
                .orderByDesc(PurchaseOrder::getId);
    }

    @Override
    public PurchaseOrder selectOrderById(Long id)
    {
        PurchaseOrder order = purchaseOrderMapper.selectById(id);
        if (order == null)
        {
            throw new ServiceException("采购订单不存在或已删除");
        }
        List<PurchaseOrderItem> items = selectItems(id);
        infoFiller.fillOrderItems(items);
        order.setItems(items);
        infoFiller.fillOrder(order);
        return order;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createOrder(PurchaseOrder order)
    {
        if (order == null)
        {
            throw new ServiceException("采购订单数据不能为空");
        }
        List<PurchaseOrderItem> items = normalize(order);
        // 快照以服务端主档为准覆盖入参，历史单据不依赖供应商/物料主档继续存在
        infoFiller.snapshotOrder(order);
        infoFiller.snapshotOrderItems(items);

        order.setAuditStatus(AUDIT_DRAFT);
        order.setPoStatus(PO_WAITING);
        if (order.getBuyerUserId() == null)
        {
            // 采购员缺省取当前登录用户，后续可按采购员筛选
            order.setBuyerUserId(SecurityUtils.getUserId());
        }
        // 主键由服务端预生成（忽略前端入参）：编码日志可用 business_id 反查单据；
        // MyBatis-Plus 的 ASSIGN_ID 对已赋值的 id 不再生成，落库仍是同一雪花值
        order.setId(IdWorker.getId());
        // 取号：与本次保存同事务（REQUIRED），订单插入失败时流水一并回滚；紧贴 insert 缩短行锁持有
        order.setPoNo(businessNumberService.generate(BUSINESS_TYPE_PO, buildNumberContext(order), order.getId()));
        purchaseOrderMapper.insert(order);

        for (PurchaseOrderItem item : items)
        {
            item.setId(null);
            item.setPoId(order.getId());
            item.setReceivedQty(BigDecimal.ZERO);
            item.setQualifiedQty(BigDecimal.ZERO);
            item.setLineStatus(LINE_WAITING);
            purchaseOrderItemMapper.insert(item);
        }
        return order.getId();
    }

    /**
     * 组装编码上下文：只放「字段目录内 + 规则真正会用到」的字段。
     * <p>
     * 键名必须与 NumberFieldCatalog / NumberFieldProvider 注册的 field 一致。
     * 当前 PURCHASE_ORDER V1 规则 = PO + yyyyMM + 5 位流水，不依赖业务字段；
     * 启用条件规则（如按采购类型分流）后在此补值，例如：
     * {@code context.put("purchaseType", order.getPurchaseType());}
     * </p>
     */
    private Map<String, Object> buildNumberContext(PurchaseOrder order)
    {
        Map<String, Object> context = new HashMap<>(4);
        return context;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateOrder(PurchaseOrder order)
    {
        if (order == null || order.getId() == null)
        {
            throw new ServiceException("采购订单ID不能为空");
        }
        // 编辑也锁订单头：与审批/关闭/收货共用同一把行锁，避免「编辑读旧状态、审批并发生效」
        PurchaseOrder existing = purchaseOrderMapper.selectByIdForUpdate(order.getId());
        if (existing == null)
        {
            throw new ServiceException("采购订单不存在或已删除");
        }
        if (!AUDIT_DRAFT.equals(existing.getAuditStatus()) && !AUDIT_REJECTED.equals(existing.getAuditStatus()))
        {
            throw new ServiceException("仅草稿或已驳回状态的采购订单允许修改");
        }
        // 编辑保存必须带版本号：漏传时拦截器会跳过乐观锁，退化成无保护的整行覆盖（DEF-005）
        OptimisticLockUtils.requireVersion(order.getVersion(), "采购订单");
        List<PurchaseOrderItem> items = normalize(order);
        infoFiller.snapshotOrder(order);
        infoFiller.snapshotOrderItems(items);

        // 单号与两个状态位不接受前端改写：单号已打印进采购合同，状态由审批/收货推进；
        // 审批快照三字段同样以库内为准，防止表单回填伪造审批人
        order.setPoNo(existing.getPoNo());
        order.setAuditStatus(existing.getAuditStatus());
        order.setPoStatus(existing.getPoStatus());
        order.setApprovedBy(existing.getApprovedBy());
        order.setApprovedTime(existing.getApprovedTime());
        order.setAuditOpinion(existing.getAuditOpinion());
        if (order.getBuyerUserId() == null)
        {
            order.setBuyerUserId(existing.getBuyerUserId());
        }
        int rows = purchaseOrderMapper.updateById(order);
        // 0 行 = 版本已被别人推进或单据已被删除。必须先判再同步明细，
        // 否则表头没写进去、明细却按新内容增删了，才是真正的不一致（DEF-005）
        OptimisticLockUtils.checkUpdated(rows, "采购订单");
        syncItems(order.getId(), items);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submitOrderChange(PurchaseOrderChangeDTO dto, String operator)
    {
        if (dto == null || dto.getOrderId() == null)
        {
            throw new ServiceException("采购订单ID不能为空");
        }
        if (StringUtils.isEmpty(dto.getChangeType()) || !CHANGE_TYPES.contains(dto.getChangeType()))
        {
            throw new ServiceException("变更类型只支持 QTY / DELIVERY / PRICE / ITEMS / MIXED");
        }
        if (StringUtils.isEmpty(dto.getChangeReason()))
        {
            throw new ServiceException("变更原因不能为空");
        }
        if (dto.getChangeReason().length() > CHANGE_REASON_MAX_LEN)
        {
            throw new ServiceException("变更原因不能超过 500 字");
        }
        if (dto.getOrder() == null)
        {
            throw new ServiceException("变更后订单内容不能为空");
        }
        // 与编辑/审批/关闭共用订单头行锁：同一订单的变更提交与审批串行，变更单号序号不并发重号
        PurchaseOrder existing = purchaseOrderMapper.selectByIdForUpdate(dto.getOrderId());
        if (existing == null)
        {
            throw new ServiceException("采购订单不存在或已删除");
        }
        if (AUDIT_DRAFT.equals(existing.getAuditStatus()) || AUDIT_REJECTED.equals(existing.getAuditStatus()))
        {
            throw new ServiceException("草稿或已驳回状态的采购订单请直接修改，不允许提交变更申请");
        }
        if (PO_CLOSED.equals(existing.getPoStatus()))
        {
            throw new ServiceException("采购订单已关闭，不允许提交变更申请");
        }
        PurchaseOrder proposed = dto.getOrder();
        if (proposed.getId() != null && !proposed.getId().equals(existing.getId()))
        {
            throw new ServiceException("变更内容中的采购订单ID与申请单不一致");
        }
        // 变更后内容按建单/改单同口径校验并重算金额，快照字段以服务端主档为准
        proposed.setId(existing.getId());
        List<PurchaseOrderItem> proposedItems = normalize(proposed);
        infoFiller.snapshotOrder(proposed);
        infoFiller.snapshotOrderItems(proposedItems);
        proposed.setItems(proposedItems);
        // 单号/审批与执行状态/审批快照/版本等受控字段以库内当前值为准，与 updateOrder 同口径
        proposed.setPoNo(existing.getPoNo());
        proposed.setAuditStatus(existing.getAuditStatus());
        proposed.setPoStatus(existing.getPoStatus());
        proposed.setVersion(existing.getVersion());
        proposed.setApprovedBy(existing.getApprovedBy());
        proposed.setApprovedTime(existing.getApprovedTime());
        proposed.setAuditOpinion(existing.getAuditOpinion());
        if (proposed.getBuyerUserId() == null)
        {
            proposed.setBuyerUserId(existing.getBuyerUserId());
        }

        List<PurchaseOrderItem> oldItems = selectItems(existing.getId());
        PurchaseOrder before = copyOrderForSnapshot(existing, oldItems);

        Long existCount = changeMapper.selectCount(new LambdaQueryWrapper<PurchaseOrderChange>()
                .eq(PurchaseOrderChange::getPoId, existing.getId()));
        long seq = (existCount == null ? 0L : existCount) + 1L;

        PurchaseOrderChange change = new PurchaseOrderChange();
        change.setId(IdWorker.getId());
        change.setChangeNo(existing.getPoNo() + "-C" + String.format("%02d", seq));
        change.setPoId(existing.getId());
        change.setPoNo(existing.getPoNo());
        change.setPoVersion(existing.getVersion());
        change.setChangeType(dto.getChangeType());
        change.setChangeReason(dto.getChangeReason());
        change.setBeforeData(toJson(before));
        change.setAfterData(toJson(proposed));
        change.setAuditStatus(AUDIT_APPROVING);
        change.setApplyBy(operator);
        change.setApplyTime(LocalDateTime.now());
        change.setCreateBy(operator);
        change.setUpdateBy(operator);
        changeMapper.insert(change);
        return change.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int approveOrderChange(Long id, String opinion, String operator)
    {
        if (id == null)
        {
            throw new ServiceException("变更单ID不能为空");
        }
        // 先锁变更单当前读：并发审批/驳回串行，已生效重复审批幂等跳过，避免二次回写订单
        PurchaseOrderChange change = changeMapper.selectByIdForUpdate(id);
        if (change == null)
        {
            throw new ServiceException("采购订单变更单不存在或已删除");
        }
        if (AUDIT_APPROVED.equals(change.getAuditStatus()))
        {
            return 1;
        }
        if (!AUDIT_APPROVING.equals(change.getAuditStatus()))
        {
            throw new ServiceException("仅审批中的采购订单变更单允许审批通过");
        }
        // 锁订单头后再回写：与编辑/关闭/收货共用同一把行锁
        PurchaseOrder order = purchaseOrderMapper.selectByIdForUpdate(change.getPoId());
        if (order == null)
        {
            throw new ServiceException("采购订单不存在或已删除");
        }
        if (AUDIT_DRAFT.equals(order.getAuditStatus()) || AUDIT_REJECTED.equals(order.getAuditStatus()))
        {
            throw new ServiceException("采购订单当前为草稿或已驳回状态，不允许应用变更");
        }
        if (PO_CLOSED.equals(order.getPoStatus()))
        {
            throw new ServiceException("采购订单已关闭，不允许应用变更");
        }
        // 申请后订单又被其它变更改过（版本推进）则拒绝套用旧快照，杜绝静默覆盖
        if (!Objects.equals(change.getPoVersion(), order.getVersion()))
        {
            throw new ServiceException("采购订单已发生变化，请驳回该变更申请后重新提交");
        }
        PurchaseOrder proposed = parseOrderSnapshot(change.getAfterData());
        if (proposed == null)
        {
            throw new ServiceException("变更单缺少变更后快照，无法应用变更");
        }
        List<PurchaseOrderItem> items = normalize(proposed);
        infoFiller.snapshotOrder(proposed);
        infoFiller.snapshotOrderItems(items);
        proposed.setItems(items);
        // 受控字段以库内当前值为准；审批状态保持已生效，变更不重置审批快照
        proposed.setId(order.getId());
        proposed.setPoNo(order.getPoNo());
        proposed.setAuditStatus(order.getAuditStatus());
        proposed.setPoStatus(order.getPoStatus());
        proposed.setDelFlag(order.getDelFlag());
        proposed.setVersion(order.getVersion());
        proposed.setApprovedBy(order.getApprovedBy());
        proposed.setApprovedTime(order.getApprovedTime());
        proposed.setAuditOpinion(order.getAuditOpinion());
        if (proposed.getBuyerUserId() == null)
        {
            proposed.setBuyerUserId(order.getBuyerUserId());
        }
        proposed.setUpdateBy(operator);
        // 带锁定读到的版本号更新：MyBatis-Plus 乐观锁推进 version，使其它待审批旧快照失效
        int rows = purchaseOrderMapper.updateById(proposed);
        OptimisticLockUtils.checkUpdated(rows, "采购订单");
        syncItems(order.getId(), items);

        PurchaseOrderChange update = new PurchaseOrderChange();
        update.setId(change.getId());
        update.setAuditStatus(AUDIT_APPROVED);
        update.setApproveBy(operator);
        update.setApproveTime(LocalDateTime.now());
        update.setApproveOpinion(truncateOpinion(
                StringUtils.isNotEmpty(opinion) ? opinion : "变更审批通过"));
        update.setUpdateBy(operator);
        changeMapper.updateById(update);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int rejectOrderChange(Long id, String opinion, String operator)
    {
        if (id == null)
        {
            throw new ServiceException("变更单ID不能为空");
        }
        PurchaseOrderChange change = changeMapper.selectByIdForUpdate(id);
        if (change == null)
        {
            throw new ServiceException("采购订单变更单不存在或已删除");
        }
        if (AUDIT_REJECTED.equals(change.getAuditStatus()))
        {
            return 1;
        }
        if (!AUDIT_APPROVING.equals(change.getAuditStatus()))
        {
            throw new ServiceException("仅审批中的采购订单变更单允许驳回");
        }
        if (StringUtils.isEmpty(opinion))
        {
            throw new ServiceException("驳回采购订单变更申请必须填写审批意见");
        }
        // 驳回只落变更单审批状态与留痕，绝不触碰订单
        PurchaseOrderChange update = new PurchaseOrderChange();
        update.setId(change.getId());
        update.setAuditStatus(AUDIT_REJECTED);
        update.setApproveBy(operator);
        update.setApproveTime(LocalDateTime.now());
        update.setApproveOpinion(truncateOpinion(opinion));
        update.setUpdateBy(operator);
        return changeMapper.updateById(update);
    }

    @Override
    public List<PurchaseOrderChange> selectOrderChanges(Long poId)
    {
        return changeMapper.selectList(new LambdaQueryWrapper<PurchaseOrderChange>()
                .eq(PurchaseOrderChange::getPoId, poId)
                .orderByDesc(PurchaseOrderChange::getGmtCreate)
                .orderByDesc(PurchaseOrderChange::getId));
    }

    @Override
    public PurchaseOrderChange selectOrderChangeById(Long id)
    {
        PurchaseOrderChange change = changeMapper.selectById(id);
        if (change == null)
        {
            throw new ServiceException("采购订单变更单不存在或已删除");
        }
        return change;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BatchDeleteResult deleteOrderByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("采购订单ID不能为空");
        }
        List<Long> deletedIds = new ArrayList<>();
        List<Long> skippedIds = new ArrayList<>();
        for (Long id : ids)
        {
            // 删除前锁订单头：与收货/审批串行，杜绝「查无收货单→并发落了一张收货单→订单被删」
            PurchaseOrder order = purchaseOrderMapper.selectByIdForUpdate(id);
            if (order == null)
            {
                skippedIds.add(id);
                continue;
            }
            if (!AUDIT_DRAFT.equals(order.getAuditStatus()) && !AUDIT_REJECTED.equals(order.getAuditStatus()))
            {
                throw new ServiceException(String.format("采购订单【%s】不是草稿/已驳回状态，不允许删除", order.getPoNo()));
            }
            Long receiptCount = purchaseReceiptMapper.selectCount(
                    new LambdaQueryWrapper<PurchaseReceipt>().eq(PurchaseReceipt::getPoId, id));
            if (receiptCount != null && receiptCount.longValue() > 0L)
            {
                throw new ServiceException(String.format("采购订单【%s】已存在收货单，不允许删除", order.getPoNo()));
            }
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("id", order.getId());
            snapshot.put("poNo", order.getPoNo());
            snapshot.put("supplierId", order.getSupplierId());
            snapshot.put("supplierCode", order.getSupplierCode());
            snapshot.put("supplierName", order.getSupplierName());
            snapshot.put("auditStatus", order.getAuditStatus());
            snapshot.put("poStatus", order.getPoStatus());
            snapshot.put("totalAmount", order.getTotalAmount());
            deleteLogService.record("ERP", "PURCHASE_ORDER", order.getId(), order.getPoNo(),
                    snapshot, null, null);
            purchaseOrderItemMapper.delete(new LambdaQueryWrapper<PurchaseOrderItem>()
                    .eq(PurchaseOrderItem::getPoId, id));
            purchaseOrderMapper.deleteById(id);
            deletedIds.add(id);
        }
        return new BatchDeleteResult(deletedIds, skippedIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int approveOrder(Long id, String opinion, String operator)
    {
        // 状态迁移先锁单再判状态（当前读）：并发审批/关闭串行，
        // 否则「读到草稿→并发关闭→再把已关闭订单审批生效」会留下矛盾状态
        PurchaseOrder order = purchaseOrderMapper.selectByIdForUpdate(id);
        if (order == null)
        {
            throw new ServiceException("采购订单不存在或已删除");
        }
        if (AUDIT_APPROVED.equals(order.getAuditStatus()))
        {
            return 1;
        }
        if (PO_CLOSED.equals(order.getPoStatus()))
        {
            throw new ServiceException("采购订单已关闭，不允许再审批生效");
        }
        if (!AUDIT_DRAFT.equals(order.getAuditStatus()) && !AUDIT_REJECTED.equals(order.getAuditStatus()))
        {
            throw new ServiceException("仅草稿或已驳回状态的采购订单允许审批生效");
        }
        if (selectItems(id).isEmpty())
        {
            throw new ServiceException("采购订单没有明细，不能审批生效");
        }
        // 审批时复核供应商有效性：草稿期间供应商可能被停用，停用后不得再进入执行
        assertSupplierPurchasable(order, "purchase_order_approve");
        PurchaseOrder update = new PurchaseOrder();
        update.setId(id);
        update.setAuditStatus(AUDIT_APPROVED);
        // 审批人/时间/意见与状态同一条 UPDATE 落库，避免出现「生效了但查不到谁批的」
        update.setApprovedBy(operator);
        update.setApprovedTime(LocalDateTime.now());
        update.setAuditOpinion(truncateOpinion(
                StringUtils.isNotEmpty(opinion) ? opinion : "审批通过，订单生效"));
        int rows = purchaseOrderMapper.updateById(update);
        writeRecord(order, ACTION_APPROVE, order.getAuditStatus(), AUDIT_APPROVED, operator,
                update.getAuditOpinion());
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int rejectOrder(Long id, String opinion, String operator)
    {
        // 与审批共用同一把行锁：驳回与并发生效互斥，状态判定始终基于锁后当前读
        PurchaseOrder order = purchaseOrderMapper.selectByIdForUpdate(id);
        if (order == null)
        {
            throw new ServiceException("采购订单不存在或已删除");
        }
        if (AUDIT_REJECTED.equals(order.getAuditStatus()))
        {
            return 1;
        }
        if (!AUDIT_DRAFT.equals(order.getAuditStatus()) && !AUDIT_APPROVING.equals(order.getAuditStatus()))
        {
            throw new ServiceException("仅草稿/审批中状态的采购订单允许驳回，已生效请先撤销审批");
        }
        // 「已驳回」必须能回答为什么被驳回：意见为空直接拒绝，不补默认文案
        if (StringUtils.isEmpty(opinion))
        {
            throw new ServiceException("驳回采购订单必须填写审批意见");
        }
        PurchaseOrder update = new PurchaseOrder();
        update.setId(id);
        update.setAuditStatus(AUDIT_REJECTED);
        update.setAuditOpinion(truncateOpinion(opinion));
        int rows = purchaseOrderMapper.updateById(update);
        writeRecord(order, ACTION_REJECT, order.getAuditStatus(), AUDIT_REJECTED, operator,
                update.getAuditOpinion());
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int withdrawOrder(Long id, String opinion, String operator)
    {
        PurchaseOrder order = purchaseOrderMapper.selectByIdForUpdate(id);
        if (order == null)
        {
            throw new ServiceException("采购订单不存在或已删除");
        }
        if (AUDIT_DRAFT.equals(order.getAuditStatus()))
        {
            return 1;
        }
        if (!AUDIT_APPROVED.equals(order.getAuditStatus()))
        {
            throw new ServiceException("仅已生效的采购订单允许撤销审批");
        }
        if (PO_CLOSED.equals(order.getPoStatus()))
        {
            throw new ServiceException("采购订单已关闭，不允许撤销审批，请保持现状留痕");
        }
        // 撤销 = 把订单拉回草稿重审：一旦有收货（含已作废的保守口径，与删除守卫同源），
        // 数量/金额已产生业务后果，不允许无痕撤回
        Long receiptCount = purchaseReceiptMapper.selectCount(
                new LambdaQueryWrapper<PurchaseReceipt>().eq(PurchaseReceipt::getPoId, id));
        if (receiptCount != null && receiptCount.longValue() > 0L)
        {
            throw new ServiceException(String.format("采购订单【%s】已存在收货单，不允许撤销审批", order.getPoNo()));
        }
        // 撤销要清空审批人/时间快照，updateById 不写 null，这里按列显式置空；
        // 全程持行锁（当前读后更新），与 close/approve 同一把锁，不依赖 @Version 条件更新
        purchaseOrderMapper.update(null, new LambdaUpdateWrapper<PurchaseOrder>()
                .eq(PurchaseOrder::getId, id)
                .set(PurchaseOrder::getAuditStatus, AUDIT_DRAFT)
                .set(PurchaseOrder::getApprovedBy, null)
                .set(PurchaseOrder::getApprovedTime, null)
                .set(PurchaseOrder::getAuditOpinion, truncateOpinion(
                        StringUtils.isNotEmpty(opinion) ? opinion : "撤销审批，订单回到草稿"))
                .set(PurchaseOrder::getUpdateBy, operator));
        writeRecord(order, ACTION_WITHDRAW, AUDIT_APPROVED, AUDIT_DRAFT, operator,
                StringUtils.isNotEmpty(opinion) ? opinion : "撤销审批，订单回到草稿");
        return 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int closeOrder(Long id)
    {
        PurchaseOrder order = purchaseOrderMapper.selectByIdForUpdate(id);
        if (order == null)
        {
            throw new ServiceException("采购订单不存在或已删除");
        }
        if (PO_CLOSED.equals(order.getPoStatus()))
        {
            return 1;
        }
        // 关闭语义 = 终止未执行完的订单（含审批后取消）：仅已生效且执行中（待执行/部分到货）允许
        if (PO_DONE.equals(order.getPoStatus()))
        {
            throw new ServiceException("采购订单已完成，不允许关闭");
        }
        if (!AUDIT_APPROVED.equals(order.getAuditStatus()))
        {
            throw new ServiceException("仅已生效的采购订单允许关闭，草稿/已驳回请修改或删除");
        }
        PurchaseOrder update = new PurchaseOrder();
        update.setId(id);
        update.setPoStatus(PO_CLOSED);
        int rows = purchaseOrderMapper.updateById(update);
        // 关闭同为状态迁移：留痕记执行状态维度（from po_status → 3），与审批流水同表可查
        writeRecord(order, ACTION_CLOSE, order.getPoStatus(), PO_CLOSED, null, "关闭采购订单");
        return rows;
    }

    @Override
    public List<PurchaseApprovalRecord> selectApprovalRecords(Long poId)
    {
        return approvalRecordMapper.selectList(new LambdaQueryWrapper<PurchaseApprovalRecord>()
                .eq(PurchaseApprovalRecord::getDocType, DOC_TYPE_PO)
                .eq(PurchaseApprovalRecord::getDocId, poId)
                .orderByDesc(PurchaseApprovalRecord::getActionTime)
                .orderByDesc(PurchaseApprovalRecord::getId));
    }

    @Override
    public List<PurchaseOrderOptionVO> selectOrderOptions(String poNo)
    {
        List<PurchaseOrder> orders = purchaseOrderMapper.selectList(new LambdaQueryWrapper<PurchaseOrder>()
                .eq(PurchaseOrder::getAuditStatus, AUDIT_APPROVED)
                .in(PurchaseOrder::getPoStatus, PO_WAITING, PO_PARTIAL)
                .like(StringUtils.isNotEmpty(poNo), PurchaseOrder::getPoNo, poNo)
                .orderByDesc(PurchaseOrder::getOrderDate)
                .last("LIMIT " + OPTION_LIMIT));
        if (orders.isEmpty())
        {
            return new ArrayList<>();
        }
        infoFiller.fillOrders(orders);
        List<PurchaseOrderOptionVO> options = new ArrayList<>(orders.size());
        for (PurchaseOrder order : orders)
        {
            PurchaseOrderOptionVO option = new PurchaseOrderOptionVO();
            option.setId(order.getId());
            option.setPoNo(order.getPoNo());
            option.setSupplierId(order.getSupplierId());
            option.setSupplierName(order.getSupplierName());
            option.setOrderDate(order.getOrderDate());
            options.add(option);
        }
        return options;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void refreshExecutionStatus(Long poId)
    {
        if (poId == null)
        {
            return;
        }
        PurchaseOrder order = purchaseOrderMapper.selectById(poId);
        if (order == null || PO_CLOSED.equals(order.getPoStatus()))
        {
            // 已关闭的订单不因收货动作自动重开：关闭是人工决定，不能被一次作废悄悄推翻
            return;
        }
        List<PurchaseOrderItem> items = selectItems(poId);
        boolean anyReceived = items.stream().anyMatch(item -> nvl(item.getReceivedQty()).signum() > 0);
        boolean allDone = !items.isEmpty() && items.stream()
                .allMatch(item -> LINE_DONE.equals(item.getLineStatus()) || LINE_CLOSED.equals(item.getLineStatus()));

        PurchaseOrder update = new PurchaseOrder();
        update.setId(poId);
        update.setPoStatus(allDone ? PO_DONE : (anyReceived ? PO_PARTIAL : PO_WAITING));
        purchaseOrderMapper.updateById(update);
    }

    /**
     * 订单明细统一校验与金额重算；返回待落库的明细集合
     */
    private List<PurchaseOrderItem> normalize(PurchaseOrder order)
    {
        List<PurchaseOrderItem> items = order.getItems();
        if (items == null || items.isEmpty())
        {
            throw new ServiceException("采购订单至少需要一条明细");
        }
        assertSupplierPurchasable(order, "purchase_order_save");
        assertMaterialsPurchasable(items);
        if (StringUtils.isEmpty(order.getCurrency()))
        {
            order.setCurrency(DEFAULT_CURRENCY);
        }
        if (order.getTaxRate() == null)
        {
            order.setTaxRate(DEFAULT_TAX_RATE);
        }
        if (order.getPaymentDays() == null)
        {
            order.setPaymentDays(DEFAULT_PAYMENT_DAYS);
        }
        if (order.getOrderDate() == null)
        {
            order.setOrderDate(LocalDate.now());
        }

        BigDecimal totalSum = BigDecimal.ZERO;
        BigDecimal untaxedSum = BigDecimal.ZERO;
        BigDecimal taxSum = BigDecimal.ZERO;
        for (int i = 0; i < items.size(); i++)
        {
            PurchaseOrderItem item = items.get(i);
            if (item == null || item.getMaterialId() == null)
            {
                throw new ServiceException(String.format("第 %d 行物料不能为空", i + 1));
            }
            BigDecimal qty = nvl(item.getOrderQty());
            if (qty.signum() <= 0)
            {
                throw new ServiceException(String.format("第 %d 行订购数量必须大于 0", i + 1));
            }
            BigDecimal unitPrice = nvl(item.getUnitPrice());
            BigDecimal taxRate = item.getTaxRate() == null ? order.getTaxRate() : item.getTaxRate();

            BigDecimal lineTotal = qty.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
            BigDecimal divisor = BigDecimal.ONE.add(taxRate.divide(HUNDRED, 6, RoundingMode.HALF_UP));
            BigDecimal lineUntaxed = lineTotal.divide(divisor, 2, RoundingMode.HALF_UP);
            BigDecimal lineTax = lineTotal.subtract(lineUntaxed);

            item.setLineNo(item.getLineNo() == null ? (i + 1) * 10 : item.getLineNo());
            item.setTaxRate(taxRate);
            item.setTotalAmount(lineTotal);
            item.setUntaxedAmount(lineUntaxed);
            item.setTaxAmount(lineTax);
            // 资产标识归一：只认 '1'，其余一律 '0'；勾选资产类必须选大类，防止绕过前端直接调接口
            String assetFlag = "1".equals(item.getAssetFlag()) ? "1" : "0";
            item.setAssetFlag(assetFlag);
            if ("1".equals(assetFlag))
            {
                if (StringUtils.isEmpty(item.getAssetCategory()))
                {
                    throw new ServiceException(String.format("第 %d 行勾选资产类后必须选择资产大类", i + 1));
                }
            }
            else
            {
                item.setAssetCategory(null);
            }

            totalSum = totalSum.add(lineTotal);
            untaxedSum = untaxedSum.add(lineUntaxed);
            taxSum = taxSum.add(lineTax);
        }
        order.setTotalAmount(totalSum.setScale(2, RoundingMode.HALF_UP));
        order.setUntaxedAmount(untaxedSum.setScale(2, RoundingMode.HALF_UP));
        order.setTaxAmount(taxSum.setScale(2, RoundingMode.HALF_UP));
        return items;
    }

    /**
     * 供应商可采购校验：存在且为启用态，与物料校验同口径，建单/改单共用。
     * 在快照前加载主档拦截，避免供应商缺失时快照为 NULL 反而绕过校验落库。
     *
     * <p>N-226-05 SCM 控制闸门（G-05a）：OBSERVE 只记决策日志、旧双检全量执行；
     * ENFORCE 下 BLOCKED / MAPPING_MISSING 阻断，NOT_BLOCKED 跳过旧启用检但保留存在检。</p>
     */
    private void assertSupplierPurchasable(PurchaseOrder order, String entry)
    {
        if (order.getSupplierId() == null)
        {
            throw new ServiceException("供应商不能为空");
        }
        Supplier supplier = supplierService.selectSupplierById(order.getSupplierId());
        if (supplier == null)
        {
            throw new ServiceException("供应商不存在或已删除");
        }
        ScmSupplierControlModeSupport.Gate gate = controlModeSupport.gate(
                supplierControlGuard, order.getSupplierId(), ScmSupplierControlBizType.PURCHASE, entry);
        if (!gate.skipLegacyStatus() && !SUPPLIER_ENABLED.equals(supplier.getStatus()))
        {
            throw new ServiceException(String.format("供应商【%s】已停用，不允许采购", supplier.getSupplierName()));
        }
        if (gate.enforceBlocked())
        {
            throw new ServiceException("SCM 管控拦截：" + gate.blockReason());
        }
    }

    /**
     * 物料可采购校验：存在且为正常态，与销售/库存模块同口径。
     * 逐行报错定位到具体行号，空物料行留给 normalize 主循环统一报错。
     */
    private void assertMaterialsPurchasable(List<PurchaseOrderItem> items)
    {
        List<Long> materialIds = new ArrayList<>();
        for (PurchaseOrderItem item : items)
        {
            if (item != null && item.getMaterialId() != null && !materialIds.contains(item.getMaterialId()))
            {
                materialIds.add(item.getMaterialId());
            }
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(materialIds);
        for (int i = 0; i < items.size(); i++)
        {
            PurchaseOrderItem item = items.get(i);
            if (item == null || item.getMaterialId() == null)
            {
                continue;
            }
            Material material = materials.get(item.getMaterialId());
            if (material == null)
            {
                throw new ServiceException(String.format("第 %d 行物料不存在或已删除", i + 1));
            }
            if (!MATERIAL_NORMAL.equals(material.getStatus()))
            {
                throw new ServiceException(String.format("第 %d 行物料【%s】已停用或淘汰，不允许采购", i + 1,
                        material.getMaterialCode()));
            }
        }
    }

    /**
     * 明细增量同步：带 ID 且属于本单的行更新，其余插入，缺失行删除
     * <p>
     * 收货回写的三个字段（累计到货/合格/行状态）一律以库内旧值为准，
     * 前端即使篡改也改不动执行进度；已发生收货的行禁止删除。
     * </p>
     */
    private void syncItems(Long poId, List<PurchaseOrderItem> newItems)
    {
        List<PurchaseOrderItem> oldItems = selectItems(poId);
        Map<Long, PurchaseOrderItem> oldMap = new java.util.HashMap<>(oldItems.size());
        for (PurchaseOrderItem old : oldItems)
        {
            if (old.getId() != null)
            {
                oldMap.put(old.getId(), old);
            }
        }

        Set<Long> keepIds = new HashSet<>();
        for (PurchaseOrderItem item : newItems)
        {
            item.setPoId(poId);
            PurchaseOrderItem old = item.getId() == null ? null : oldMap.get(item.getId());
            if (old != null)
            {
                BigDecimal received = nvl(old.getReceivedQty());
                if (item.getOrderQty().compareTo(received) < 0)
                {
                    throw new ServiceException(String.format("第 %d 行订购数量不能小于已收货数量", item.getLineNo()));
                }
                item.setReceivedQty(received);
                item.setQualifiedQty(nvl(old.getQualifiedQty()));
                item.setLineStatus(StringUtils.isNotEmpty(old.getLineStatus()) ? old.getLineStatus() : LINE_WAITING);
                purchaseOrderItemMapper.updateById(item);
                keepIds.add(item.getId());
            }
            else
            {
                item.setId(null);
                item.setReceivedQty(BigDecimal.ZERO);
                item.setQualifiedQty(BigDecimal.ZERO);
                item.setLineStatus(LINE_WAITING);
                purchaseOrderItemMapper.insert(item);
                keepIds.add(item.getId());
            }
        }
        for (PurchaseOrderItem old : oldItems)
        {
            if (keepIds.contains(old.getId()))
            {
                continue;
            }
            if (nvl(old.getReceivedQty()).signum() > 0)
            {
                throw new ServiceException(
                        String.format("已发生收货的订单明细行（行号 %d）不允许删除", old.getLineNo()));
            }
            purchaseOrderItemMapper.deleteById(old.getId());
        }
        // 取消资产类的行不允许残留大类（updateById 不写 null，这里显式清一次）；
        // asset_flag 在 DDL 里是 NOT NULL DEFAULT '0'，存量行不会命中 NULL 漏网
        purchaseOrderItemMapper.update(null, new LambdaUpdateWrapper<PurchaseOrderItem>()
                .eq(PurchaseOrderItem::getPoId, poId)
                .ne(PurchaseOrderItem::getAssetFlag, "1")
                .isNotNull(PurchaseOrderItem::getAssetCategory)
                .set(PurchaseOrderItem::getAssetCategory, null));
    }

    private List<PurchaseOrderItem> selectItems(Long poId)
    {
        return purchaseOrderItemMapper.selectList(new LambdaQueryWrapper<PurchaseOrderItem>()
                .eq(PurchaseOrderItem::getPoId, poId)
                .orderByAsc(PurchaseOrderItem::getLineNo)
                .orderByAsc(PurchaseOrderItem::getId));
    }

    /**
     * 写一条审批留痕（惯例对齐合约变更流水 AgreementChange：只追加、不改写）
     */
    private void writeRecord(PurchaseOrder order, String action, String from, String to,
            String operator, String opinion)
    {
        PurchaseApprovalRecord record = new PurchaseApprovalRecord();
        record.setDocType(DOC_TYPE_PO);
        record.setDocId(order.getId());
        record.setDocNo(order.getPoNo());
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

    /**
     * 变更前快照：复制订单头字段并挂上当前明细，序列化为可回溯且可反序列化的 JSON
     */
    private PurchaseOrder copyOrderForSnapshot(PurchaseOrder order, List<PurchaseOrderItem> items)
    {
        PurchaseOrder snapshot = new PurchaseOrder();
        snapshot.setId(order.getId());
        snapshot.setPoNo(order.getPoNo());
        snapshot.setSupplierId(order.getSupplierId());
        snapshot.setBuyerUserId(order.getBuyerUserId());
        snapshot.setOrderDate(order.getOrderDate());
        snapshot.setDeliveryDate(order.getDeliveryDate());
        snapshot.setCurrency(order.getCurrency());
        snapshot.setTaxRate(order.getTaxRate());
        snapshot.setUntaxedAmount(order.getUntaxedAmount());
        snapshot.setTaxAmount(order.getTaxAmount());
        snapshot.setTotalAmount(order.getTotalAmount());
        snapshot.setPaymentDays(order.getPaymentDays());
        snapshot.setAuditStatus(order.getAuditStatus());
        snapshot.setPoStatus(order.getPoStatus());
        snapshot.setDelFlag(order.getDelFlag());
        snapshot.setVersion(order.getVersion());
        snapshot.setSupplierCode(order.getSupplierCode());
        snapshot.setSupplierName(order.getSupplierName());
        snapshot.setApprovedBy(order.getApprovedBy());
        snapshot.setApprovedTime(order.getApprovedTime());
        snapshot.setAuditOpinion(order.getAuditOpinion());
        snapshot.setRemark(order.getRemark());
        snapshot.setItems(items);
        return snapshot;
    }

    /**
     * 快照序列化：after_data 是审批通过后回写订单的唯一依据，序列化失败必须中止提交，
     * 不能像纯留痕那样降级为空对象（否则审批时无内容可套用）。
     */
    private String toJson(Object payload)
    {
        try
        {
            ObjectMapper mapper = objectMapper != null ? objectMapper : DEFAULT_MAPPER;
            return mapper.writeValueAsString(payload);
        }
        catch (Exception e)
        {
            log.warn("采购订单变更快照序列化失败", e);
            throw new ServiceException("采购订单变更快照序列化失败，请稍后重试");
        }
    }

    /**
     * 快照反序列化：after_data -> 目标订单内容（订单头 + 明细）
     */
    private PurchaseOrder parseOrderSnapshot(String json)
    {
        if (StringUtils.isEmpty(json))
        {
            return null;
        }
        try
        {
            ObjectMapper mapper = objectMapper != null ? objectMapper : DEFAULT_MAPPER;
            return mapper.readValue(json, PurchaseOrder.class);
        }
        catch (Exception e)
        {
            log.warn("采购订单变更快照解析失败", e);
            throw new ServiceException("采购订单变更快照解析失败，无法应用变更");
        }
    }

    private BigDecimal nvl(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO : value;
    }
}
