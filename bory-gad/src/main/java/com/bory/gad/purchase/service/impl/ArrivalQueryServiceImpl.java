package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.Arrival;
import com.bory.gad.purchase.domain.ArrivalItem;
import com.bory.gad.purchase.dto.ArrivalQuery;
import com.bory.gad.purchase.mapper.ArrivalItemMapper;
import com.bory.gad.purchase.mapper.ArrivalMapper;
import com.bory.gad.purchase.service.ArrivalQueryService;
import com.bory.gad.purchase.vo.ArrivalItemVO;
import com.bory.gad.purchase.vo.ArrivalVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 到货登记读侧实现：查询强制带公司范围，动作由服务端计算。 */
@Service
public class ArrivalQueryServiceImpl implements ArrivalQueryService {

    private static final int MAX_PAGE_SIZE = 200;

    private final ArrivalMapper arrivalMapper;

    private final ArrivalItemMapper arrivalItemMapper;

    public ArrivalQueryServiceImpl(ArrivalMapper arrivalMapper, ArrivalItemMapper arrivalItemMapper) {
        this.arrivalMapper = arrivalMapper;
        this.arrivalItemMapper = arrivalItemMapper;
    }

    @Override
    public IPage<ArrivalVO> page(ArrivalQuery query) {
        if (query == null || query.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), MAX_PAGE_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LambdaQueryWrapper<Arrival> wrapper = baseScope(query.getCompanyId())
                .eq(query.getTaskId() != null, Arrival::getTaskId, query.getTaskId())
                .eq(query.getExecutionId() != null, Arrival::getExecutionId, query.getExecutionId())
                .eq(query.getRequestId() != null, Arrival::getRequestId, query.getRequestId())
                .eq(StringUtils.hasText(query.getStatus()), Arrival::getStatus, trim(query.getStatus()));
        applyDateRange(wrapper, query.getArrivalDateFrom(), query.getArrivalDateTo());
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(Arrival::getArrivalNo, keyword).or().like(Arrival::getSupplierNameSnapshot, keyword));
        }
        wrapper.orderByDesc(Arrival::getArrivalDate).orderByDesc(Arrival::getId);
        IPage<Arrival> source = arrivalMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Set<Long> referenced = referencedIds(query.getCompanyId(), source.getRecords());
        return source.convert(row -> toVO(row, false, actionsOf(row, referenced.contains(row.getId()))));
    }

    @Override
    public ArrivalVO detail(Long companyId, Long id) {
        Arrival arrival = require(companyId, id);
        return toVO(arrival, true, actionsOf(arrival));
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        return actionsOf(require(companyId, id));
    }

    @Override
    public List<ArrivalVO> acceptanceCandidates(Long companyId, Long taskId, int limit) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        int size = limit <= 0 ? 20 : Math.min(limit, MAX_PAGE_SIZE);
        LambdaQueryWrapper<Arrival> wrapper = baseScope(companyId)
                .in(Arrival::getStatus, Arrival.STATUS_REGISTERED, Arrival.STATUS_PARTIAL_ACCEPTED)
                .eq(taskId != null, Arrival::getTaskId, taskId)
                // 仍有未验明细才可发起验收：EXISTS 由子查询承担，避免整表加载后内存过滤
                .exists("SELECT 1 FROM gad_arrival_item ai WHERE ai.arrival_id = gad_arrival.id"
                        + " AND ai.company_id = " + companyId + " AND ai.del_flag = '0'"
                        + " AND ai.arrived_qty > ai.accepted_qty + ai.unaccepted_qty")
                .orderByDesc(Arrival::getArrivalDate)
                .last("LIMIT " + size);
        List<ArrivalVO> result = new ArrayList<>();
        for (Arrival arrival : arrivalMapper.selectList(wrapper)) {
            result.add(toVO(arrival, true, actionsOf(arrival)));
        }
        return result;
    }

    private LambdaQueryWrapper<Arrival> baseScope(Long companyId) {
        return Wrappers.<Arrival>lambdaQuery().eq(Arrival::getCompanyId, companyId);
    }

    private void applyDateRange(LambdaQueryWrapper<Arrival> wrapper, String from, String to) {
        LocalDateTime start = ArrivalTxService.parseDateTime(from, "到货起始日期");
        if (start != null) {
            wrapper.ge(Arrival::getArrivalDate, start);
        }
        LocalDateTime end = ArrivalTxService.parseDateTime(to, "到货截止日期");
        if (end != null) {
            // 只给日期时按整天截止（含当日 23:59:59.999）
            wrapper.lt(Arrival::getArrivalDate, to.length() <= 10 ? end.plusDays(1) : end);
        }
    }

    /** 列表动作探测：整页 REGISTERED 用一条 SQL 取引用集，避免逐行 count 造成 N+1。 */
    private Set<Long> referencedIds(Long companyId, List<Arrival> rows) {
        List<Long> ids = new ArrayList<>();
        for (Arrival row : rows) {
            if (Arrival.STATUS_REGISTERED.equals(row.getStatus())) {
                ids.add(row.getId());
            }
        }
        return ids.isEmpty() ? Collections.emptySet()
                : new HashSet<>(arrivalMapper.listReferencedArrivalIds(companyId, ids));
    }

    /** 动作口径与状态矩阵一致：编辑仅限未被验收引用的 REGISTERED，ACCEPTED 后才允许发起入库。 */
    private List<String> actionsOf(Arrival arrival) {
        return actionsOf(arrival, arrivalMapper.countActiveReceipts(arrival.getCompanyId(), arrival.getId()) > 0);
    }

    private List<String> actionsOf(Arrival arrival, boolean referenced) {
        List<String> actions = new ArrayList<>();
        String status = arrival.getStatus();
        if (Arrival.STATUS_REGISTERED.equals(status)) {
            if (!referenced) {
                actions.add(SupplyActions.EDIT);
                actions.add(SupplyActions.CANCEL);
            }
            actions.add(SupplyActions.ACCEPT);
        } else if (Arrival.STATUS_PARTIAL_ACCEPTED.equals(status)) {
            actions.add(SupplyActions.ACCEPT);
        } else if (Arrival.STATUS_ACCEPTED.equals(status)) {
            actions.add(SupplyActions.INBOUND);
        }
        return actions;
    }

    private Arrival require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或到货登记ID");
        }
        Arrival arrival = arrivalMapper.selectOne(Wrappers.<Arrival>lambdaQuery()
                .eq(Arrival::getId, id)
                .eq(Arrival::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (arrival == null) {
            throw new ServiceException("到货登记不存在或无权访问");
        }
        return arrival;
    }

    private ArrivalVO toVO(Arrival arrival, boolean withItems, List<String> actions) {
        ArrivalVO vo = new ArrivalVO();
        vo.setId(ValueFormats.id(arrival.getId()));
        vo.setCompanyId(ValueFormats.id(arrival.getCompanyId()));
        vo.setArrivalNo(arrival.getArrivalNo());
        vo.setArrivalDate(ValueFormats.dateTime(arrival.getArrivalDate()));
        vo.setTaskId(ValueFormats.id(arrival.getTaskId()));
        vo.setExecutionId(ValueFormats.id(arrival.getExecutionId()));
        vo.setRequestId(ValueFormats.id(arrival.getRequestId()));
        vo.setSupplierId(ValueFormats.id(arrival.getSupplierId()));
        vo.setSupplierName(arrival.getSupplierNameSnapshot());
        vo.setReceiverId(ValueFormats.id(arrival.getReceiverId()));
        vo.setReceiverDeptId(ValueFormats.id(arrival.getReceiverDeptId()));
        vo.setDeliveryLocationId(ValueFormats.id(arrival.getDeliveryLocationId()));
        vo.setDeliveryAddress(arrival.getDeliveryAddressSnapshot());
        vo.setStatus(arrival.getStatus());
        vo.setArrivedQtyTotal(ValueFormats.decimal(arrival.getArrivedQtyTotal()));
        vo.setAttachmentRefs(arrival.getAttachmentRefs());
        vo.setRemark(arrival.getRemark());
        vo.setCreatedBy(ValueFormats.id(arrival.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(arrival.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(arrival.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(arrival.getUpdatedAt()));
        vo.setVersion(arrival.getVersionNo());
        vo.setAvailableActions(actions);
        if (withItems) {
            List<ArrivalItemVO> items = new ArrayList<>();
            BigDecimal accepted = BigDecimal.ZERO;
            for (ArrivalItem item : arrivalItemMapper.selectList(Wrappers.<ArrivalItem>lambdaQuery()
                    .eq(ArrivalItem::getArrivalId, arrival.getId())
                    .orderByAsc(ArrivalItem::getArrivalLineNo))) {
                items.add(toItemVO(item));
                accepted = accepted.add(nvl(item.getAcceptedQty()));
            }
            vo.setItems(items);
            vo.setAcceptedQtyTotal(accepted.toPlainString());
        }
        return vo;
    }

    private ArrivalItemVO toItemVO(ArrivalItem item) {
        ArrivalItemVO vo = new ArrivalItemVO();
        vo.setId(ValueFormats.id(item.getId()));
        vo.setArrivalId(ValueFormats.id(item.getArrivalId()));
        vo.setArrivalLineNo(item.getArrivalLineNo());
        vo.setExecutionItemId(ValueFormats.id(item.getExecutionItemId()));
        vo.setRequestLineId(ValueFormats.id(item.getRequestLineId()));
        vo.setItemId(ValueFormats.id(item.getItemId()));
        vo.setItemCode(item.getItemCodeSnapshot());
        vo.setItemName(item.getItemNameSnapshot());
        vo.setUnitCode(item.getUnitCode());
        vo.setArrivedQty(ValueFormats.decimal(item.getArrivedQty()));
        vo.setAcceptedQty(ValueFormats.decimal(item.getAcceptedQty()));
        vo.setUnacceptedQty(ValueFormats.decimal(item.getUnacceptedQty()));
        vo.setUninspectedQty(nvl(item.getArrivedQty()).subtract(nvl(item.getAcceptedQty()))
                .subtract(nvl(item.getUnacceptedQty())).max(BigDecimal.ZERO).toPlainString());
        vo.setLotNo(item.getLotNo());
        vo.setCreatedAt(ValueFormats.dateTime(item.getCreatedAt()));
        return vo;
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
