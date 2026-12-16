package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.Acceptance;
import com.bory.gad.purchase.domain.AcceptanceLine;
import com.bory.gad.purchase.domain.Arrival;
import com.bory.gad.purchase.dto.AcceptanceQuery;
import com.bory.gad.purchase.mapper.AcceptanceLineMapper;
import com.bory.gad.purchase.mapper.AcceptanceMapper;
import com.bory.gad.purchase.mapper.ArrivalMapper;
import com.bory.gad.purchase.service.AcceptanceQueryService;
import com.bory.gad.purchase.vo.AcceptanceLineVO;
import com.bory.gad.purchase.vo.AcceptanceVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 验收单读侧实现：查询强制带公司范围，动作由服务端按状态 + 当前登录人计算。 */
@Service
public class AcceptanceQueryServiceImpl implements AcceptanceQueryService {

    private static final int MAX_PAGE_SIZE = 200;

    private final AcceptanceMapper acceptanceMapper;

    private final AcceptanceLineMapper acceptanceLineMapper;

    private final ArrivalMapper arrivalMapper;

    public AcceptanceQueryServiceImpl(AcceptanceMapper acceptanceMapper,
                                      AcceptanceLineMapper acceptanceLineMapper,
                                      ArrivalMapper arrivalMapper) {
        this.acceptanceMapper = acceptanceMapper;
        this.acceptanceLineMapper = acceptanceLineMapper;
        this.arrivalMapper = arrivalMapper;
    }

    @Override
    public IPage<AcceptanceVO> page(AcceptanceQuery query) {
        if (query == null || query.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), MAX_PAGE_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LambdaQueryWrapper<Acceptance> wrapper = baseScope(query.getCompanyId())
                .eq(query.getArrivalId() != null, Acceptance::getArrivalId, query.getArrivalId())
                .eq(query.getTaskId() != null, Acceptance::getTaskId, query.getTaskId())
                .eq(query.getRequestId() != null, Acceptance::getRequestId, query.getRequestId())
                .eq(StringUtils.hasText(query.getStatus()), Acceptance::getStatus, trim(query.getStatus()))
                .eq(StringUtils.hasText(query.getInboundStatus()), Acceptance::getInboundStatus,
                        trim(query.getInboundStatus()));
        applyDateRange(wrapper, query.getReceiptDateFrom(), query.getReceiptDateTo());
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.like(Acceptance::getReceiptNo, keyword);
        }
        wrapper.orderByDesc(Acceptance::getReceiptDate).orderByDesc(Acceptance::getId);
        IPage<Acceptance> source = acceptanceMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return source.convert(row -> toVO(row, false, actionsOf(row)));
    }

    @Override
    public AcceptanceVO detail(Long companyId, Long id) {
        Acceptance acceptance = require(companyId, id);
        return toVO(acceptance, true, actionsOf(acceptance));
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        return actionsOf(require(companyId, id));
    }

    @Override
    public List<AcceptanceVO> inboundable(Long companyId, Long arrivalId, int limit) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        int size = limit <= 0 ? 20 : Math.min(limit, MAX_PAGE_SIZE);
        List<Acceptance> rows = acceptanceMapper.selectList(baseScope(companyId)
                .eq(Acceptance::getStatus, Acceptance.STATUS_ACCEPTED)
                .eq(Acceptance::getClosedFlag, "0")
                .ne(Acceptance::getInboundStatus, Acceptance.INBOUND_COMPLETED)
                .eq(arrivalId != null, Acceptance::getArrivalId, arrivalId)
                .orderByDesc(Acceptance::getReceiptDate)
                .last("LIMIT " + size));
        List<AcceptanceVO> result = new ArrayList<>();
        for (Acceptance acceptance : rows) {
            result.add(toVO(acceptance, true, actionsOf(acceptance)));
        }
        return result;
    }

    private LambdaQueryWrapper<Acceptance> baseScope(Long companyId) {
        return Wrappers.<Acceptance>lambdaQuery().eq(Acceptance::getCompanyId, companyId);
    }

    private void applyDateRange(LambdaQueryWrapper<Acceptance> wrapper, String from, String to) {
        LocalDateTime start = ArrivalTxService.parseDateTime(from, "验收起始日期");
        if (start != null) {
            wrapper.ge(Acceptance::getReceiptDate, start);
        }
        LocalDateTime end = ArrivalTxService.parseDateTime(to, "验收截止日期");
        if (end != null) {
            wrapper.lt(Acceptance::getReceiptDate, trim(to).length() <= 10 ? end.plusDays(1) : end);
        }
    }

    /** 动作计算含自审禁止：需复核的单据不把复核动作给验收人/创建人（02.5.3.2.4 D08）。 */
    private List<String> actionsOf(Acceptance acceptance) {
        List<String> actions = new ArrayList<>();
        Long operatorId = OperatorContext.current().getOperatorId();
        String status = acceptance.getStatus();
        if (Acceptance.STATUS_DRAFT.equals(status)) {
            actions.add(SupplyActions.EDIT);
            actions.add(SupplyActions.SUBMIT);
            actions.add(SupplyActions.CANCEL);
            return actions;
        }
        if (Acceptance.STATUS_SUBMITTED.equals(status)) {
            boolean selfReview = "1".equals(acceptance.getNeedReview())
                    && (java.util.Objects.equals(acceptance.getCreatedBy(), operatorId)
                    || java.util.Objects.equals(acceptance.getInspectorId(), operatorId)
                    || java.util.Objects.equals(acceptance.getSubmittedBy(), operatorId));
            if (!selfReview) {
                actions.add(SupplyActions.REVIEW);
                actions.add(SupplyActions.REJECT);
            }
            return actions;
        }
        if (Acceptance.STATUS_ACCEPTED.equals(status)
                && !"1".equals(acceptance.getClosedFlag())
                && !Acceptance.INBOUND_COMPLETED.equals(acceptance.getInboundStatus())) {
            actions.add(SupplyActions.INBOUND);
        }
        return actions;
    }

    private Acceptance require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或验收单ID");
        }
        Acceptance acceptance = acceptanceMapper.selectOne(Wrappers.<Acceptance>lambdaQuery()
                .eq(Acceptance::getId, id)
                .eq(Acceptance::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (acceptance == null) {
            throw new ServiceException("验收单不存在或无权访问");
        }
        return acceptance;
    }

    private AcceptanceVO toVO(Acceptance acceptance, boolean withLines, List<String> actions) {
        AcceptanceVO vo = new AcceptanceVO();
        vo.setId(ValueFormats.id(acceptance.getId()));
        vo.setCompanyId(ValueFormats.id(acceptance.getCompanyId()));
        vo.setReceiptNo(acceptance.getReceiptNo());
        vo.setReceiptDate(ValueFormats.dateTime(acceptance.getReceiptDate()));
        vo.setSourceType(acceptance.getSourceType());
        vo.setArrivalId(ValueFormats.id(acceptance.getArrivalId()));
        vo.setTaskId(ValueFormats.id(acceptance.getTaskId()));
        vo.setExecutionId(ValueFormats.id(acceptance.getExecutionId()));
        vo.setRequestId(ValueFormats.id(acceptance.getRequestId()));
        vo.setSupplierId(ValueFormats.id(acceptance.getSupplierId()));
        vo.setReceiverDeptId(ValueFormats.id(acceptance.getReceiverDeptId()));
        vo.setReceiptType(acceptance.getReceiptType());
        vo.setNeedReview(acceptance.getNeedReview());
        vo.setStatus(acceptance.getStatus());
        vo.setSubmittedBy(ValueFormats.id(acceptance.getSubmittedBy()));
        vo.setSubmittedAt(ValueFormats.dateTime(acceptance.getSubmittedAt()));
        vo.setInspectorId(ValueFormats.id(acceptance.getInspectorId()));
        vo.setInspectedAt(ValueFormats.dateTime(acceptance.getInspectedAt()));
        vo.setReviewResult(acceptance.getReviewResult());
        vo.setReviewComment(acceptance.getReviewComment());
        vo.setReviewerConfirmId(ValueFormats.id(acceptance.getReviewerConfirmId()));
        vo.setReviewerConfirmAt(ValueFormats.dateTime(acceptance.getReviewerConfirmAt()));
        vo.setInboundStatus(acceptance.getInboundStatus());
        vo.setClosedFlag(acceptance.getClosedFlag());
        vo.setTotalQty(ValueFormats.decimal(acceptance.getTotalQty()));
        vo.setAcceptedQty(ValueFormats.decimal(acceptance.getAcceptedQty()));
        vo.setRejectedQty(ValueFormats.decimal(acceptance.getRejectedQty()));
        vo.setRemark(acceptance.getRemark());
        vo.setVersion(acceptance.getVersionNo());
        vo.setCreatedBy(ValueFormats.id(acceptance.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(acceptance.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(acceptance.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(acceptance.getUpdatedAt()));
        vo.setAvailableActions(actions);
        if (acceptance.getArrivalId() != null) {
            vo.setArrivalNo(arrivalNo(acceptance.getCompanyId(), acceptance.getArrivalId()));
        }
        if (withLines) {
            List<AcceptanceLineVO> lines = new ArrayList<>();
            for (AcceptanceLine line : acceptanceLineMapper.selectByReceipt(acceptance.getId())) {
                lines.add(toLineVO(line));
            }
            vo.setLines(lines);
        }
        return vo;
    }

    private String arrivalNo(Long companyId, Long arrivalId) {
        Arrival arrival = arrivalMapper.selectOne(Wrappers.<Arrival>lambdaQuery()
                .select(Arrival::getArrivalNo)
                .eq(Arrival::getId, arrivalId)
                .eq(Arrival::getCompanyId, companyId)
                .last("LIMIT 1"));
        return arrival == null ? null : arrival.getArrivalNo();
    }

    private AcceptanceLineVO toLineVO(AcceptanceLine line) {
        AcceptanceLineVO vo = new AcceptanceLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setReceiptId(ValueFormats.id(line.getReceiptId()));
        vo.setLineNo(line.getLineNo());
        vo.setRequestLineId(ValueFormats.id(line.getRequestLineId()));
        vo.setArrivalItemId(ValueFormats.id(line.getArrivalItemId()));
        vo.setExecutionItemId(ValueFormats.id(line.getExecutionItemId()));
        vo.setItemId(ValueFormats.id(line.getItemId()));
        vo.setItemCode(line.getItemCodeSnapshot());
        vo.setItemName(line.getItemNameSnapshot());
        vo.setUnitCode(line.getUnitCode());
        vo.setOrderedQty(ValueFormats.decimal(line.getOrderedQty()));
        vo.setReceivedQty(ValueFormats.decimal(line.getReceivedQty()));
        vo.setQualifiedQty(ValueFormats.decimal(line.getQualifiedQty()));
        vo.setUnqualifiedQty(ValueFormats.decimal(line.getUnqualifiedQty()));
        vo.setExcessQty(ValueFormats.decimal(line.getExcessQty()));
        vo.setReturnType(line.getReturnType());
        vo.setLineStatus(line.getLineStatus());
        vo.setInventoryQty(ValueFormats.decimal(line.getInventoryQty()));
        vo.setInboundableQty(remaining(line).toPlainString());
        vo.setDirectDeliveryQty(ValueFormats.decimal(line.getDirectDeliveryQty()));
        vo.setUnitPrice(ValueFormats.decimal(line.getUnitPrice()));
        vo.setAmount(ValueFormats.decimal(line.getAmount()));
        vo.setLotNo(line.getLotNo());
        vo.setQualityResult(line.getQualityResult());
        vo.setDisposition(line.getDisposition());
        vo.setTargetLocationId(ValueFormats.id(line.getTargetLocationId()));
        vo.setRemark(line.getRemark());
        return vo;
    }

    private static BigDecimal remaining(AcceptanceLine line) {
        BigDecimal qualified = line.getQualifiedQty() == null ? BigDecimal.ZERO : line.getQualifiedQty();
        BigDecimal inbound = line.getInventoryQty() == null ? BigDecimal.ZERO : line.getInventoryQty();
        return qualified.subtract(inbound).max(BigDecimal.ZERO);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
