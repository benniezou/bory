package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.purchase.domain.PurchaseOrderLink;
import com.bory.gad.purchase.domain.Requisition;
import com.bory.gad.purchase.domain.RequisitionLine;
import com.bory.gad.purchase.dto.PurchaseOrderLinkQuery;
import com.bory.gad.purchase.dto.PurchaseOrderLinkUpsertRequest;
import com.bory.gad.purchase.mapper.PurchaseOrderLinkMapper;
import com.bory.gad.purchase.mapper.RequisitionLineMapper;
import com.bory.gad.purchase.mapper.RequisitionMapper;
import com.bory.gad.purchase.service.PurchaseOrderLinkService;
import com.bory.gad.purchase.vo.PurchaseOrderLinkVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 采购申请行与采购订单行关联（GAD-02.2.7）。
 *
 * <p>建立关联时校验申请单与申请行归属当前公司，同一申请行—订单行不允许重复关联。
 */
@Service
public class PurchaseOrderLinkServiceImpl implements PurchaseOrderLinkService {

    static final String BIZ = "GAD_PURCHASE_ORDER_LINK";

    private static final String LABEL = "采购订单关联记录";

    private static final String STATUS_LINKED = "LINKED";

    private static final String STATUS_UNLINKED = "UNLINKED";

    private final PurchaseOrderLinkMapper linkMapper;

    private final RequisitionMapper requisitionMapper;

    private final RequisitionLineMapper requisitionLineMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final AuditTrail auditTrail;

    public PurchaseOrderLinkServiceImpl(PurchaseOrderLinkMapper linkMapper, RequisitionMapper requisitionMapper,
                                        RequisitionLineMapper requisitionLineMapper,
                                        IdempotencyGuard idempotencyGuard,
                                        CompanyScopeResolver companyScopeResolver, AuditTrail auditTrail) {
        this.linkMapper = linkMapper;
        this.requisitionMapper = requisitionMapper;
        this.requisitionLineMapper = requisitionLineMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.auditTrail = auditTrail;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<PurchaseOrderLinkVO> page(PurchaseOrderLinkQuery query) {
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<PurchaseOrderLink> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<PurchaseOrderLink>lambdaQuery()
                .eq(PurchaseOrderLink::getCompanyId, companyId)
                .eq(query.getRequestId() != null, PurchaseOrderLink::getRequestId, query.getRequestId())
                .eq(query.getPurchaseOrderId() != null, PurchaseOrderLink::getPurchaseOrderId, query.getPurchaseOrderId())
                .orderByDesc(PurchaseOrderLink::getCreatedAt)
                .orderByDesc(PurchaseOrderLink::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(PurchaseOrderLink::getPurchaseOrderNo, kw)
                    .or().like(PurchaseOrderLink::getSourceEventId, kw));
        }
        IPage<PurchaseOrderLink> source = linkMapper.selectPage(page, wrapper);
        Page<PurchaseOrderLinkVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        Map<Long, String> requestNos = loadRequestNos(source.getRecords());
        result.setRecords(source.getRecords().stream()
                .map(link -> toVO(link, requestNos.get(link.getRequestId())))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public PurchaseOrderLinkVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        PurchaseOrderLink link = require(company, id);
        String requestNo = null;
        if (link.getRequestId() != null) {
            Requisition requisition = requisitionMapper.selectOne(Wrappers.<Requisition>lambdaQuery()
                    .eq(Requisition::getId, link.getRequestId())
                    .last("LIMIT 1"));
            requestNo = requisition == null ? null : requisition.getRequestNo();
        }
        return toVO(link, requestNo);
    }

    // ------------------------------------------------------------ 写动作

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(PurchaseOrderLinkUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getRequestId() == null) {
            throw new ServiceException("缺少采购申请ID");
        }
        if (request.getRequestLineId() == null) {
            throw new ServiceException("缺少采购申请行ID");
        }
        if (request.getPurchaseOrderId() == null) {
            throw new ServiceException("缺少采购订单ID");
        }
        if (request.getOrderedQty() == null || request.getOrderedQty().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("关联订单数量必须大于 0");
        }
        String purchaseOrderNo = trimToNull(request.getPurchaseOrderNo(), 64);
        String orderStatus = trimToNull(request.getOrderStatus(), 32);
        String sourceEventId = trimToNull(request.getSourceEventId(), 128);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CREATE", str(companyId),
                str(request.getRequestId()), str(request.getRequestLineId()), str(request.getPurchaseOrderId()),
                purchaseOrderNo == null ? "" : purchaseOrderNo, str(request.getPurchaseOrderLineId()),
                str(request.getSupplierId()), request.getOrderedQty().toPlainString(),
                orderStatus == null ? "" : orderStatus, sourceEventId == null ? "" : sourceEventId));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        Requisition requisition = requisitionMapper.selectOne(Wrappers.<Requisition>lambdaQuery()
                .eq(Requisition::getId, request.getRequestId())
                .eq(Requisition::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (requisition == null) {
            throw new ServiceException("采购申请不存在或无权访问");
        }
        List<RequisitionLine> lines = requisitionLineMapper.selectByRequest(request.getRequestId());
        boolean lineFound = lines != null && lines.stream()
                .anyMatch(line -> Objects.equals(line.getId(), request.getRequestLineId()));
        if (!lineFound) {
            throw new ServiceException("采购申请行不存在或不属于该采购申请");
        }
        var dupWrapper = Wrappers.<PurchaseOrderLink>lambdaQuery()
                .eq(PurchaseOrderLink::getCompanyId, companyId)
                .eq(PurchaseOrderLink::getRequestLineId, request.getRequestLineId())
                .eq(PurchaseOrderLink::getPurchaseOrderId, request.getPurchaseOrderId());
        if (request.getPurchaseOrderLineId() == null) {
            dupWrapper.isNull(PurchaseOrderLink::getPurchaseOrderLineId);
        } else {
            dupWrapper.eq(PurchaseOrderLink::getPurchaseOrderLineId, request.getPurchaseOrderLineId());
        }
        Long duplicates = linkMapper.selectCount(dupWrapper);
        if (duplicates != null && duplicates > 0) {
            throw new ServiceException("该采购申请行与采购订单行已建立关联");
        }
        LocalDateTime now = LocalDateTime.now();
        PurchaseOrderLink link = new PurchaseOrderLink();
        link.setCompanyId(companyId);
        link.setRequestId(request.getRequestId());
        link.setRequestLineId(request.getRequestLineId());
        link.setPurchaseOrderId(request.getPurchaseOrderId());
        link.setPurchaseOrderNo(purchaseOrderNo);
        link.setPurchaseOrderLineId(request.getPurchaseOrderLineId());
        link.setSupplierId(request.getSupplierId());
        link.setOrderedQty(request.getOrderedQty());
        link.setOrderStatus(orderStatus);
        link.setSourceEventId(sourceEventId);
        link.setLinkedAt(now);
        link.setCreatedAt(now);
        linkMapper.insert(link);
        auditTrail.logStatus(companyId, BIZ, link.getId(), StatusLog.DIM_BUSINESS,
                null, STATUS_LINKED, "CREATE", operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, link.getId(), companyId, operator.getOperatorId());
        return String.valueOf(link.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REMOVE", str(companyId), str(id)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        PurchaseOrderLink link = require(companyId, id);
        int rows = linkMapper.delete(Wrappers.<PurchaseOrderLink>lambdaQuery()
                .eq(PurchaseOrderLink::getId, link.getId())
                .eq(PurchaseOrderLink::getCompanyId, companyId));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, link.getId(), StatusLog.DIM_BUSINESS,
                STATUS_LINKED, STATUS_UNLINKED, "REMOVE", operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, link.getId(), companyId, operator.getOperatorId());
    }

    // ------------------------------------------------------------ 内部

    private PurchaseOrderLink require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少关联记录ID");
        }
        PurchaseOrderLink link = linkMapper.selectOne(Wrappers.<PurchaseOrderLink>lambdaQuery()
                .eq(PurchaseOrderLink::getId, id)
                .eq(PurchaseOrderLink::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (link == null) {
            throw new ServiceException("关联记录不存在或无权访问");
        }
        return link;
    }

    private Map<Long, String> loadRequestNos(List<PurchaseOrderLink> records) {
        Map<Long, String> map = new HashMap<>();
        if (records == null || records.isEmpty()) {
            return map;
        }
        List<Long> ids = records.stream().map(PurchaseOrderLink::getRequestId).filter(Objects::nonNull)
                .distinct().collect(Collectors.toList());
        if (!ids.isEmpty()) {
            for (Requisition requisition : requisitionMapper.selectBatchIds(ids)) {
                map.put(requisition.getId(), requisition.getRequestNo());
            }
        }
        return map;
    }

    private PurchaseOrderLinkVO toVO(PurchaseOrderLink link, String requestNo) {
        PurchaseOrderLinkVO vo = new PurchaseOrderLinkVO();
        vo.setId(String.valueOf(link.getId()));
        vo.setCompanyId(String.valueOf(link.getCompanyId()));
        vo.setRequestId(id(link.getRequestId()));
        vo.setRequestNo(requestNo);
        vo.setRequestLineId(id(link.getRequestLineId()));
        vo.setPurchaseOrderId(id(link.getPurchaseOrderId()));
        vo.setPurchaseOrderNo(link.getPurchaseOrderNo());
        vo.setPurchaseOrderLineId(id(link.getPurchaseOrderLineId()));
        vo.setSupplierId(id(link.getSupplierId()));
        vo.setOrderedQty(decimal(link.getOrderedQty()));
        vo.setOrderStatus(link.getOrderStatus());
        vo.setSourceEventId(link.getSourceEventId());
        vo.setLinkedAt(dateTime(link.getLinkedAt()));
        vo.setCreatedAt(dateTime(link.getCreatedAt()));
        return vo;
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String id(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String decimal(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static String dateTime(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trimToNull(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new ServiceException("内容超长，最多 " + maxLength + " 字符");
        }
        return trimmed;
    }
}
