package com.bory.gad.purchase.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.purchase.domain.PurchaseExecution;
import com.bory.gad.purchase.domain.PurchaseExecutionItem;
import com.bory.gad.purchase.dto.PurchaseExecutionQuery;
import com.bory.gad.purchase.mapper.PurchaseExecutionItemMapper;
import com.bory.gad.purchase.mapper.PurchaseExecutionMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskAssigneeMapper;
import com.bory.gad.purchase.service.PurchaseExecutionQueryService;
import com.bory.gad.purchase.vo.PurchaseExecutionItemVO;
import com.bory.gad.purchase.vo.PurchaseExecutionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 采购执行读侧：查询强制带公司范围，动作列表由服务端计算。 */
@Service
public class PurchaseExecutionQueryServiceImpl implements PurchaseExecutionQueryService {

    private static final Logger log = LoggerFactory.getLogger(PurchaseExecutionQueryServiceImpl.class);

    private final PurchaseExecutionMapper executionMapper;

    private final PurchaseExecutionItemMapper itemMapper;

    private final PurchaseTaskAssigneeMapper userMapper;

    private final ObjectMapper objectMapper;

    public PurchaseExecutionQueryServiceImpl(PurchaseExecutionMapper executionMapper,
                                             PurchaseExecutionItemMapper itemMapper,
                                             PurchaseTaskAssigneeMapper userMapper,
                                             ObjectMapper objectMapper) {
        this.executionMapper = executionMapper;
        this.itemMapper = itemMapper;
        this.userMapper = userMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public IPage<PurchaseExecutionVO> page(PurchaseExecutionQuery query) {
        if (query.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LambdaQueryWrapper<PurchaseExecution> wrapper = Wrappers.<PurchaseExecution>lambdaQuery()
                .eq(PurchaseExecution::getCompanyId, query.getCompanyId())
                .eq(query.getTaskId() != null, PurchaseExecution::getTaskId, query.getTaskId())
                .eq(query.getRequestId() != null, PurchaseExecution::getRequestId, query.getRequestId())
                .eq(query.getSupplierId() != null, PurchaseExecution::getSupplierId, query.getSupplierId())
                .eq(StringUtils.hasText(query.getExecutionType()), PurchaseExecution::getExecutionType,
                        trim(query.getExecutionType()))
                .eq(StringUtils.hasText(query.getStatus()), PurchaseExecution::getStatus,
                        trim(query.getStatus()))
                .ge(query.getDateFrom() != null, PurchaseExecution::getPurchaseDate,
                        parseDate(query.getDateFrom()))
                .le(query.getDateTo() != null, PurchaseExecution::getPurchaseDate, parseDate(query.getDateTo()));
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(PurchaseExecution::getExecutionNo, keyword)
                    .or().like(PurchaseExecution::getTaskNoSnapshot, keyword)
                    .or().like(PurchaseExecution::getSupplierNameSnapshot, keyword));
        }
        if (Boolean.TRUE.equals(query.getOnlyMine())) {
            wrapper.eq(PurchaseExecution::getExecutorId, OperatorContext.current().getOperatorId());
        } else if (query.getExecutorId() != null) {
            wrapper.eq(PurchaseExecution::getExecutorId, query.getExecutorId());
        }
        wrapper.orderByDesc(PurchaseExecution::getUpdatedAt).orderByDesc(PurchaseExecution::getId);
        Map<Long, String> nameCache = new HashMap<>();
        IPage<PurchaseExecution> source = executionMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return source.convert(execution -> toVO(execution, nameCache));
    }

    @Override
    public PurchaseExecutionVO detail(Long companyId, Long id) {
        PurchaseExecution execution = requireExecution(companyId, id);
        PurchaseExecutionVO vo = toVO(execution, new HashMap<>());
        List<PurchaseExecutionItemVO> items = new ArrayList<>();
        for (PurchaseExecutionItem item : itemMapper.selectList(
                Wrappers.<PurchaseExecutionItem>lambdaQuery()
                        .eq(PurchaseExecutionItem::getExecutionId, execution.getId())
                        .orderByAsc(PurchaseExecutionItem::getId))) {
            items.add(toItemVO(item));
        }
        vo.setItems(items);
        vo.setAvailableActions(computeActions(execution));
        return vo;
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        return computeActions(requireExecution(companyId, id));
    }

    private List<String> computeActions(PurchaseExecution execution) {
        List<String> actions = new ArrayList<>();
        String status = execution.getStatus();
        if (PurchaseExecution.STATUS_DRAFT.equals(status)) {
            actions.addAll(Arrays.asList("EDIT", "SUBMIT", "CANCEL"));
        } else if (PurchaseExecution.STATUS_SUBMITTED.equals(status)) {
            actions.addAll(Arrays.asList("CONFIRM", "RETURN", "CANCEL"));
        } else if (PurchaseExecution.STATUS_CONFIRMED.equals(status)) {
            actions.add("REVERSE");
            if (PurchaseExecution.TYPE_ORDER.equals(execution.getExecutionType())
                    && !PurchaseExecution.PO_SYNCED.equals(execution.getPoSyncStatus())) {
                actions.add("LINK_ORDER");
            }
        }
        return actions;
    }

    private PurchaseExecutionVO toVO(PurchaseExecution execution, Map<Long, String> nameCache) {
        PurchaseExecutionVO vo = new PurchaseExecutionVO();
        vo.setId(str(execution.getId()));
        vo.setCompanyId(str(execution.getCompanyId()));
        vo.setExecutionNo(execution.getExecutionNo());
        vo.setTaskId(str(execution.getTaskId()));
        vo.setTaskNoSnapshot(execution.getTaskNoSnapshot());
        vo.setRequestId(str(execution.getRequestId()));
        vo.setExecutionType(execution.getExecutionType());
        vo.setAuthorizationBasis(execution.getAuthorizationBasis());
        vo.setSupplierId(str(execution.getSupplierId()));
        vo.setSupplierNameSnapshot(execution.getSupplierNameSnapshot());
        vo.setExecutorId(str(execution.getExecutorId()));
        if (execution.getExecutorId() != null) {
            vo.setExecutorName(nameCache.computeIfAbsent(execution.getExecutorId(), uid -> {
                Map<String, Object> snapshot = userMapper.selectUserSnapshot(uid);
                return snapshot == null ? "" : String.valueOf(snapshot.get("nickName"));
            }));
        }
        vo.setPurchaseDate(execution.getPurchaseDate() == null ? null : execution.getPurchaseDate().toString());
        vo.setAmount(dec(execution.getAmount()));
        vo.setTaxAmount(dec(execution.getTaxAmount()));
        vo.setCurrencyCode(execution.getCurrencyCode());
        vo.setStatus(execution.getStatus());
        vo.setPoSyncStatus(execution.getPoSyncStatus());
        vo.setPoRefNo(execution.getPoRefNo());
        vo.setConfirmedBy(str(execution.getConfirmedBy()));
        vo.setConfirmedAt(execution.getConfirmedAt() == null ? null : execution.getConfirmedAt().toString());
        vo.setRejectReason(execution.getRejectReason());
        vo.setReversalOfId(str(execution.getReversalOfId()));
        vo.setReverseReason(execution.getReverseReason());
        vo.setSplitCheckNote(execution.getSplitCheckNote());
        vo.setAttachmentRefs(readJson(execution.getAttachmentRefs()));
        vo.setRemark(execution.getRemark());
        vo.setVersion(execution.getVersionNo());
        vo.setCreatedBy(str(execution.getCreatedBy()));
        vo.setCreatedAt(execution.getCreatedAt() == null ? null : execution.getCreatedAt().toString());
        vo.setUpdatedBy(str(execution.getUpdatedBy()));
        vo.setUpdatedAt(execution.getUpdatedAt() == null ? null : execution.getUpdatedAt().toString());
        return vo;
    }

    private PurchaseExecutionItemVO toItemVO(PurchaseExecutionItem item) {
        PurchaseExecutionItemVO vo = new PurchaseExecutionItemVO();
        vo.setId(str(item.getId()));
        vo.setExecutionId(str(item.getExecutionId()));
        vo.setTaskItemId(str(item.getTaskItemId()));
        vo.setRequestLineId(str(item.getRequestLineId()));
        vo.setItemId(str(item.getItemId()));
        vo.setItemCodeSnapshot(item.getItemCodeSnapshot());
        vo.setItemNameSnapshot(item.getItemNameSnapshot());
        vo.setSpecificationSnapshot(item.getSpecificationSnapshot());
        vo.setUnitCode(item.getUnitCode());
        vo.setStockUnitCode(item.getStockUnitCode());
        vo.setConversionFactor(dec(item.getConversionFactor()));
        vo.setPurchasedQty(dec(item.getPurchasedQty()));
        vo.setStockQty(dec(item.getStockQty()));
        vo.setUnitPrice(dec(item.getUnitPrice()));
        vo.setAmount(dec(item.getAmount()));
        vo.setCurrencyCode(item.getCurrencyCode());
        vo.setSupplierItemCode(item.getSupplierItemCode());
        vo.setLineType(item.getLineType());
        vo.setRemark(item.getRemark());
        return vo;
    }

    private List<String> readJson(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() { });
        } catch (tools.jackson.core.JacksonException ex) {
            log.warn("采购执行单附件引用非合法 JSON，返回空列表: jsonLength={}", json.length(), ex);
            return Collections.emptyList();
        }
    }

    private PurchaseExecution requireExecution(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或执行单ID");
        }
        PurchaseExecution execution = executionMapper.selectOne(Wrappers.<PurchaseExecution>lambdaQuery()
                .eq(PurchaseExecution::getId, id)
                .eq(PurchaseExecution::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (execution == null) {
            throw new ServiceException("采购执行单不存在或无权访问");
        }
        return execution;
    }

    private static LocalDate parseDate(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            throw new ServiceException("日期格式需为 yyyy-MM-dd");
        }
    }

    private static String str(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String dec(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
