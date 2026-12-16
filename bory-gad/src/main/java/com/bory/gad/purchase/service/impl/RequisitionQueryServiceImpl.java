package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.PurchaseRequestChange;
import com.bory.gad.purchase.domain.Requisition;
import com.bory.gad.purchase.domain.RequisitionLine;
import com.bory.gad.purchase.dto.RequisitionQuery;
import com.bory.gad.purchase.mapper.PurchaseRequestChangeMapper;
import com.bory.gad.purchase.mapper.RequisitionLineMapper;
import com.bory.gad.purchase.mapper.RequisitionMapper;
import com.bory.gad.purchase.service.RequisitionQueryService;
import com.bory.gad.purchase.vo.PurchaseRequestChangeVO;
import com.bory.gad.purchase.vo.RequisitionLineVO;
import com.bory.gad.purchase.vo.RequisitionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 请购单读侧（GAD-02.1.3）。
 *
 * <p>availableActions 按「业务态 × 审核态 × 关闭标志」计算（02.5.3.2.1）；
 * 关闭态（closed_flag=2）不再给任何动作（REQ-X10）。
 */
@Service
public class RequisitionQueryServiceImpl implements RequisitionQueryService {

    private static final int PAGE_MAX_SIZE = 200;

    private final RequisitionMapper requisitionMapper;

    private final RequisitionLineMapper lineMapper;

    private final PurchaseRequestChangeMapper changeMapper;

    public RequisitionQueryServiceImpl(RequisitionMapper requisitionMapper, RequisitionLineMapper lineMapper,
                                       PurchaseRequestChangeMapper changeMapper) {
        this.requisitionMapper = requisitionMapper;
        this.lineMapper = lineMapper;
        this.changeMapper = changeMapper;
    }

    @Override
    public IPage<RequisitionVO> page(RequisitionQuery query) {
        if (query.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LambdaQueryWrapper<Requisition> wrapper = Wrappers.<Requisition>lambdaQuery()
                .eq(Requisition::getCompanyId, query.getCompanyId())
                .eq(StringUtils.hasText(query.getStatus()), Requisition::getStatus, trim(query.getStatus()))
                .eq(StringUtils.hasText(query.getReviewStatus()), Requisition::getReviewStatus,
                        trim(query.getReviewStatus()))
                .eq(query.getApplicantId() != null, Requisition::getApplicantId, query.getApplicantId())
                .eq(query.getApplicantDeptId() != null, Requisition::getApplicantDeptId, query.getApplicantDeptId())
                .eq(StringUtils.hasText(query.getDemandType()), Requisition::getDemandType, trim(query.getDemandType()))
                .eq(StringUtils.hasText(query.getPriority()), Requisition::getPriority, trim(query.getPriority()))
                .ge(StringUtils.hasText(query.getStartDate()), Requisition::getRequestDate,
                        parseDate(query.getStartDate(), "开始日期"))
                .le(StringUtils.hasText(query.getEndDate()), Requisition::getRequestDate,
                        parseDate(query.getEndDate(), "结束日期"));
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(Requisition::getRequestNo, keyword).or().like(Requisition::getRequestReason, keyword));
        }
        wrapper.orderByDesc(Requisition::getRequestDate).orderByDesc(Requisition::getId);
        IPage<Requisition> source = requisitionMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return source.convert(this::toVO);
    }

    @Override
    public RequisitionVO detail(Long companyId, Long id) {
        Requisition current = require(companyId, id);
        RequisitionVO vo = toVO(current);
        List<RequisitionLineVO> lines = new ArrayList<>();
        for (RequisitionLine line : lineMapper.selectByRequest(id)) {
            lines.add(toLineVO(line));
        }
        vo.setLines(lines);
        return vo;
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        return actions(require(companyId, id));
    }

    /** 变更留痕列表（02.1.3 §6）：倒序，前后快照原样透出。 */
    @Override
    public List<PurchaseRequestChangeVO> changes(Long companyId, Long id) {
        require(companyId, id);
        List<PurchaseRequestChangeVO> result = new ArrayList<>();
        for (PurchaseRequestChange row : changeMapper.selectByRequest(companyId, id)) {
            result.add(toChangeVO(row));
        }
        return result;
    }

    private static PurchaseRequestChangeVO toChangeVO(PurchaseRequestChange row) {
        PurchaseRequestChangeVO vo = new PurchaseRequestChangeVO();
        vo.setId(str(row.getId()));
        vo.setCompanyId(str(row.getCompanyId()));
        vo.setRequestId(str(row.getRequestId()));
        vo.setChangeNo(row.getChangeNo());
        vo.setChangeType(row.getChangeType());
        vo.setBeforeSnapshot(row.getBeforeSnapshot());
        vo.setAfterSnapshot(row.getAfterSnapshot());
        vo.setChangeReason(row.getChangeReason());
        vo.setApplicantId(str(row.getApplicantId()));
        vo.setReviewStatus(row.getReviewStatus());
        vo.setReviewerId(str(row.getReviewerId()));
        vo.setReviewedAt(time(row.getReviewedAt()));
        vo.setRemark(row.getRemark());
        vo.setVersion(row.getVersionNo());
        vo.setCreatedAt(time(row.getCreatedAt()));
        return vo;
    }

    Requisition require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或申请单ID");
        }
        Requisition current = requisitionMapper.selectOne(Wrappers.<Requisition>lambdaQuery()
                .eq(Requisition::getId, id)
                .eq(Requisition::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (current == null) {
            throw new ServiceException("采购申请单不存在或无权访问");
        }
        return current;
    }

    /** 动作矩阵（业务态权威）：REVIEW/REJECT 归审核人，WITHDRAW 归提交人，服务端另有身份校验。 */
    static List<String> actions(Requisition req) {
        if ("2".equals(req.getClosedFlag())) {
            return Collections.emptyList();
        }
        String status = req.getStatus();
        if (RequisitionTxService.ST_DRAFT.equals(status)) {
            return Arrays.asList(SupplyActions.EDIT, SupplyActions.SUBMIT);
        }
        if (RequisitionTxService.ST_SUBMITTED.equals(status)) {
            return Arrays.asList(SupplyActions.WITHDRAW, SupplyActions.REVIEW, SupplyActions.REJECT);
        }
        if (RequisitionTxService.ST_REJECTED.equals(status)) {
            return Arrays.asList(SupplyActions.EDIT, SupplyActions.SUBMIT);
        }
        if (RequisitionTxService.ST_RETURNED.equals(status)) {
            // 变更后返审：等待复核人重审，或提交人撤回继续编辑
            return Arrays.asList(SupplyActions.WITHDRAW, SupplyActions.REVIEW, SupplyActions.REJECT);
        }
        if (RequisitionTxService.ST_APPROVED.equals(status)) {
            return Arrays.asList(SupplyActions.CHANGE, SupplyActions.CANCEL);
        }
        if (RequisitionTxService.ST_ORDERING.equals(status)
                || RequisitionTxService.ST_PARTIAL_RECEIVED.equals(status)) {
            // 执行中不可整单取消（D03），进度由回写推进；此处不猜前端按钮
            return Collections.emptyList();
        }
        if (RequisitionTxService.ST_COMPLETED.equals(status)) {
            return Collections.singletonList(SupplyActions.CLOSE);
        }
        return Collections.emptyList();
    }

    private RequisitionVO toVO(Requisition req) {
        RequisitionVO vo = new RequisitionVO();
        vo.setId(str(req.getId()));
        vo.setCompanyId(str(req.getCompanyId()));
        vo.setRequestNo(req.getRequestNo());
        vo.setRequestDate(date(req.getRequestDate()));
        vo.setApplicantId(str(req.getApplicantId()));
        vo.setApplicantDeptId(str(req.getApplicantDeptId()));
        vo.setRequestReason(req.getRequestReason());
        vo.setRequiredDate(date(req.getRequiredDate()));
        vo.setDeliveryLocationId(str(req.getDeliveryLocationId()));
        vo.setDeliveryAddressSnapshot(req.getDeliveryAddressSnapshot());
        vo.setReceiverName(req.getReceiverName());
        vo.setReceiverPhone(req.getReceiverPhone());
        vo.setAttachmentRefs(req.getAttachmentRefs());
        vo.setBudgetState(req.getBudgetState());
        vo.setBudgetRef(req.getBudgetRef());
        vo.setBudgetAbsentReason(req.getBudgetAbsentReason());
        vo.setCostCenterId(str(req.getCostCenterId()));
        vo.setProjectRef(req.getProjectRef());
        vo.setPriority(req.getPriority());
        vo.setDemandType(req.getDemandType());
        vo.setEstimatedAmount(dec(req.getEstimatedAmount()));
        vo.setCurrencyCode(req.getCurrencyCode());
        vo.setStatus(req.getStatus());
        vo.setReviewStatus(req.getReviewStatus());
        vo.setChangeCount(req.getChangeCount());
        vo.setLastChangeType(req.getLastChangeType());
        vo.setClosedFlag(req.getClosedFlag());
        vo.setClosedBy(str(req.getClosedBy()));
        vo.setClosedAt(time(req.getClosedAt()));
        vo.setCloseReason(req.getCloseReason());
        vo.setSubmittedBy(str(req.getSubmittedBy()));
        vo.setSubmittedAt(time(req.getSubmittedAt()));
        vo.setReviewerId(str(req.getReviewerId()));
        vo.setReviewedAt(time(req.getReviewedAt()));
        vo.setReviewResult(req.getReviewResult());
        vo.setReviewComment(req.getReviewComment());
        vo.setCancelledBy(str(req.getCancelledBy()));
        vo.setCancelledAt(time(req.getCancelledAt()));
        vo.setCancelReason(req.getCancelReason());
        vo.setRemark(req.getRemark());
        vo.setVersion(req.getVersionNo());
        vo.setCreatedBy(str(req.getCreatedBy()));
        vo.setCreatedAt(time(req.getCreatedAt()));
        vo.setUpdatedBy(str(req.getUpdatedBy()));
        vo.setUpdatedAt(time(req.getUpdatedAt()));
        vo.setAvailableActions(actions(req));
        return vo;
    }

    static RequisitionLineVO toLineVO(RequisitionLine line) {
        RequisitionLineVO vo = new RequisitionLineVO();
        vo.setId(str(line.getId()));
        vo.setRequestId(str(line.getRequestId()));
        vo.setLineNo(line.getLineNo());
        vo.setItemId(str(line.getItemId()));
        vo.setItemCode(line.getItemCodeSnapshot());
        vo.setItemName(line.getItemNameSnapshot());
        vo.setCategoryId(str(line.getCategoryId()));
        vo.setCategoryName(line.getCategoryNameSnapshot());
        vo.setItemType(line.getItemTypeSnapshot());
        vo.setInventoryControl(line.getInventoryControlSnapshot());
        vo.setQualityControl(line.getQualityControlSnapshot());
        vo.setNeedReview(line.getNeedReview());
        vo.setSpecification(line.getSpecificationSnapshot());
        vo.setLineType(line.getLineType());
        vo.setUnitCode(line.getUnitCode());
        vo.setStockUnitCode(line.getStockUnitCode());
        vo.setConversionFactor(dec(line.getConversionFactor()));
        vo.setRequestedQty(dec(line.getRequestedQty()));
        vo.setApprovedQty(dec(line.getApprovedQty()));
        vo.setAssignedQty(dec(line.getAssignedQty()));
        vo.setPurchasedQty(dec(line.getPurchasedQty()));
        vo.setOrderedQty(dec(line.getOrderedQty()));
        vo.setReceivedQty(dec(line.getReceivedQty()));
        vo.setStockedQty(dec(line.getStockedQty()));
        vo.setDeliveredQty(dec(line.getDeliveredQty()));
        vo.setCancelledQty(dec(line.getCancelledQty()));
        vo.setEstimatedPrice(dec(line.getEstimatedPrice()));
        vo.setEstimatedAmount(dec(line.getEstimatedAmount()));
        vo.setTaxRate(dec(line.getTaxRate()));
        vo.setPreferredSupplierId(str(line.getPreferredSupplierId()));
        vo.setDeliveryLocationId(str(line.getDeliveryLocationId()));
        vo.setRequiredDate(date(line.getRequiredDate()));
        vo.setAttachmentIds(line.getAttachmentIds());
        vo.setPurchaseOrderRef(line.getPurchaseOrderRef());
        vo.setPurchaseOrderId(str(line.getPurchaseOrderId()));
        vo.setLineStatus(line.getLineStatus());
        vo.setDeliveryProgress(line.getDeliveryProgress());
        vo.setRemark(line.getRemark());
        vo.setCreatedAt(time(line.getCreatedAt()));
        vo.setUpdatedAt(time(line.getUpdatedAt()));
        return vo;
    }

    private static LocalDate parseDate(String value, String label) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception ex) {
            throw new ServiceException(label + "格式需为 yyyy-MM-dd");
        }
    }

    private static String str(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String dec(java.math.BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static String date(LocalDate value) {
        return value == null ? null : value.toString();
    }

    private static String time(java.time.LocalDateTime value) {
        return value == null ? null : value.toString().replace('T', ' ');
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
