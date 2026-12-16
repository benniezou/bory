package com.bory.qms.service.impl;

import java.math.BigDecimal;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.dto.QmsDtos.HoldCreateDTO;
import com.bory.qms.domain.dto.QmsDtos.HoldReleaseDTO;
import com.bory.qms.domain.QmQualityHold;
import com.bory.qms.domain.QmQualityHoldEvent;
import com.bory.qms.mapper.QmQualityHoldEventMapper;
import com.bory.qms.mapper.QmQualityHoldMapper;
import com.bory.qms.noncon.domain.Nonconformance;
import com.bory.qms.noncon.mapper.NonconformanceMapper;
import com.bory.qms.service.IQmsStatusLogService;
import com.bory.qms.service.IQualityHoldService;
import com.bory.qms.service.IQualityOutboxService;
import com.bory.system.service.IBusinessCodeService;

/**
 * 质量冻结服务实现
 * <p>
 * 释放规则：releaseQty &gt; 0 且累计释放 ≤ 冻结数量；释放事件必须记录质量授权人
 * （authorized_by/at），同时投递 QUALITY_RELEASE 发件箱事件供库存模块解冻。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class QualityHoldServiceImpl implements IQualityHoldService
{
    @Autowired
    private QmQualityHoldMapper holdMapper;

    @Autowired
    private QmQualityHoldEventMapper eventMapper;

    @Autowired
    private NonconformanceMapper ncrMapper;

    @Autowired
    private IQmsStatusLogService statusLogService;

    @Autowired
    private IQualityOutboxService outboxService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<QmQualityHold> selectPage(Page<QmQualityHold> page, QmQualityHold query)
    {
        QmQualityHold q = query == null ? new QmQualityHold() : query;
        return holdMapper.selectPage(page, new LambdaQueryWrapper<QmQualityHold>()
                .like(StringUtils.hasText(q.getHoldNo()), QmQualityHold::getHoldNo, q.getHoldNo())
                .eq(StringUtils.hasText(q.getHoldStatus()), QmQualityHold::getHoldStatus, q.getHoldStatus())
                .eq(StringUtils.hasText(q.getHoldScope()), QmQualityHold::getHoldScope, q.getHoldScope())
                .eq(StringUtils.hasText(q.getInventoryRefType()), QmQualityHold::getInventoryRefType, q.getInventoryRefType())
                .eq(q.getNcrId() != null, QmQualityHold::getNcrId, q.getNcrId())
                .eq(q.getMaterialId() != null, QmQualityHold::getMaterialId, q.getMaterialId())
                .like(StringUtils.hasText(q.getBatchNo()), QmQualityHold::getBatchNo, q.getBatchNo())
                .eq(q.getWarehouseId() != null, QmQualityHold::getWarehouseId, q.getWarehouseId())
                .orderByDesc(QmQualityHold::getCreatedAt)
                .orderByDesc(QmQualityHold::getId));
    }

    @Override
    public Map<String, Object> detail(Long id)
    {
        QmQualityHold hold = get(id);
        Map<String, Object> result = new HashMap<>();
        result.put("hold", hold);
        result.put("ncr", hold.getNcrId() == null ? null : ncrMapper.selectById(hold.getNcrId()));
        result.put("events", eventMapper.selectList(new LambdaQueryWrapper<QmQualityHoldEvent>()
                .eq(QmQualityHoldEvent::getHoldId, id)
                .orderByAsc(QmQualityHoldEvent::getCreatedAt)
                .orderByAsc(QmQualityHoldEvent::getId)));
        return result;
    }

    @Override
    public QmQualityHold get(Long id)
    {
        QmQualityHold hold = id == null ? null : holdMapper.selectById(id);
        if (hold == null)
        {
            throw new ServiceException("质量冻结记录不存在：" + id);
        }
        return hold;
    }

    @Override
    public List<QmQualityHold> selectByNcr(Long ncrId)
    {
        return holdMapper.selectList(new LambdaQueryWrapper<QmQualityHold>()
                .eq(QmQualityHold::getNcrId, ncrId)
                .orderByAsc(QmQualityHold::getId));
    }

    @Override
    public List<QmQualityHold> selectActiveByNcr(Long ncrId)
    {
        return holdMapper.selectList(new LambdaQueryWrapper<QmQualityHold>()
                .eq(QmQualityHold::getNcrId, ncrId)
                .in(QmQualityHold::getHoldStatus, QmsStatus.HoldStatus.HELD, QmsStatus.HoldStatus.PARTIAL_RELEASE));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HoldCreateDTO dto, Long userId)
    {
        if (dto == null)
        {
            throw new ServiceException("冻结参数为空");
        }
        if (!StringUtils.hasText(dto.getHoldScope()))
        {
            throw new ServiceException("冻结范围必填");
        }
        if (!List.of("LOT", "DEFECT_QTY", "SELECTED_QTY").contains(dto.getHoldScope()))
        {
            throw new ServiceException("冻结范围非法：" + dto.getHoldScope());
        }
        if (!StringUtils.hasText(dto.getInventoryRefType()))
        {
            throw new ServiceException("库存对象类型必填");
        }
        if (!List.of("RECEIPT_LINE", "INVENTORY_LOT", "WIP_LOT", "FINISHED_LOT", "OTHER")
                .contains(dto.getInventoryRefType()))
        {
            throw new ServiceException("库存对象类型非法：" + dto.getInventoryRefType());
        }
        if (dto.getHoldQty() == null || dto.getHoldQty().signum() <= 0)
        {
            throw new ServiceException("冻结数量必须大于 0");
        }
        // qm_quality_hold.ncr_id 为 NOT NULL 且无默认值：先校验再落库，避免直调接口命中库侧约束返回 500
        if (dto.getNcrId() == null)
        {
            throw new ServiceException("手工冻结需关联不合格品处理单（NCR），请先在「不合格品处理」创建 NCR 后再冻结");
        }
        if (ncrMapper.selectById(dto.getNcrId()) == null)
        {
            throw new ServiceException("关联的不合格品处理单（NCR）不存在：" + dto.getNcrId());
        }
        QmQualityHold hold = new QmQualityHold();
        hold.setHoldNo(businessCodeService.generate(QmsStatus.CodeRule.HOLD));
        hold.setNcrId(dto.getNcrId());
        hold.setHoldScope(dto.getHoldScope());
        hold.setInventoryRefType(dto.getInventoryRefType());
        hold.setInventoryRefId(dto.getInventoryRefId());
        hold.setMaterialId(dto.getMaterialId());
        hold.setBatchNo(dto.getBatchNo());
        hold.setWarehouseId(dto.getWarehouseId());
        hold.setLocationId(dto.getLocationId());
        hold.setHoldQty(dto.getHoldQty());
        hold.setReleasedQty(BigDecimal.ZERO);
        hold.setHoldStatus(QmsStatus.HoldStatus.HELD);
        hold.setHoldReason(dto.getHoldReason());
        hold.setHeldBy(userId);
        hold.setHeldAt(new Date());
        holdMapper.insert(hold);

        Long eventId = insertEvent(hold, QmsStatus.HoldEventType.HOLD, hold.getHoldQty(), BigDecimal.ZERO,
                hold.getHoldQty(), dto.getHoldReason(), userId, null, null);
        enqueueHoldEvent(hold, eventId, QmsStatus.EventType.QUALITY_HOLD, hold.getHoldQty(), dto.getHoldReason());
        if (hold.getNcrId() != null)
        {
            statusLogService.log(QmsStatus.BusinessType.HOLD, hold.getId(), null, hold.getHoldStatus(),
                    "质量冻结：" + (dto.getHoldReason() == null ? "" : dto.getHoldReason()), userId);
        }
        return hold.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createAutoHold(Nonconformance ncr, Long userId)
    {
        if (ncr == null || ncr.getId() == null)
        {
            throw new ServiceException("自动冻结缺少不合格单");
        }
        BigDecimal qty = ncr.getDefectQty() == null ? BigDecimal.ZERO : ncr.getDefectQty();
        if (qty.signum() <= 0 && ncr.getAffectedQty() != null)
        {
            qty = ncr.getAffectedQty();
        }
        if (qty.signum() <= 0)
        {
            throw new ServiceException("不合格数量与受影响数量均为 0，无法自动冻结");
        }
        HoldCreateDTO dto = new HoldCreateDTO();
        dto.setNcrId(ncr.getId());
        dto.setHoldScope("LOT");
        dto.setMaterialId(ncr.getMaterialId());
        dto.setBatchNo(ncr.getBatchNo());
        dto.setHoldQty(qty);
        dto.setHoldReason("检验不合格自动冻结：" + (ncr.getNcrNo() == null ? "" : ncr.getNcrNo()));
        if (ncr.getProductionOrderId() != null)
        {
            dto.setInventoryRefType("WIP_LOT");
            dto.setInventoryRefId(ncr.getProductionOrderId());
        }
        else if (QmsStatus.SourceType.PO_RECEIPT.equals(ncr.getSourceType()))
        {
            dto.setInventoryRefType("RECEIPT_LINE");
        }
        else
        {
            dto.setInventoryRefType("OTHER");
            dto.setInventoryRefId(ncr.getSourceOrderId());
        }
        return create(dto, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void release(HoldReleaseDTO dto, Long userId)
    {
        if (dto == null || dto.getHoldId() == null)
        {
            throw new ServiceException("冻结记录ID必填");
        }
        QmQualityHold hold = get(dto.getHoldId());
        if (!QmsStatus.HoldStatus.HELD.equals(hold.getHoldStatus())
                && !QmsStatus.HoldStatus.PARTIAL_RELEASE.equals(hold.getHoldStatus()))
        {
            throw new ServiceException("当前冻结状态不允许释放：" + hold.getHoldStatus());
        }
        if (dto.getReleaseQty() == null || dto.getReleaseQty().signum() <= 0)
        {
            throw new ServiceException("释放数量必须大于 0");
        }
        BigDecimal released = hold.getReleasedQty() == null ? BigDecimal.ZERO : hold.getReleasedQty();
        BigDecimal afterReleased = released.add(dto.getReleaseQty());
        if (afterReleased.compareTo(hold.getHoldQty()) > 0)
        {
            throw new ServiceException("累计释放数量超过冻结数量：" + hold.getHoldNo());
        }
        if (!StringUtils.hasText(dto.getReason()))
        {
            throw new ServiceException("释放原因必填");
        }
        BigDecimal beforeRemain = hold.getHoldQty().subtract(released);
        BigDecimal afterRemain = hold.getHoldQty().subtract(afterReleased);
        Date now = new Date();
        String from = hold.getHoldStatus();
        hold.setReleasedQty(afterReleased);
        hold.setHoldStatus(afterReleased.compareTo(hold.getHoldQty()) == 0
                ? QmsStatus.HoldStatus.RELEASED : QmsStatus.HoldStatus.PARTIAL_RELEASE);
        hold.setLastReleaseBy(userId);
        hold.setLastReleaseAt(now);
        hold.setUpdatedAt(now);
        holdMapper.updateById(hold);

        Long eventId = insertEvent(hold, QmsStatus.HoldEventType.RELEASE, dto.getReleaseQty(), beforeRemain,
                afterRemain, dto.getReason(), userId, userId, now);
        enqueueHoldEvent(hold, eventId, QmsStatus.EventType.QUALITY_RELEASE, dto.getReleaseQty(), dto.getReason());
        statusLogService.log(QmsStatus.BusinessType.HOLD, hold.getId(), from, hold.getHoldStatus(),
                dto.getReason(), userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long holdId, String reason, Long userId)
    {
        QmQualityHold hold = get(holdId);
        if (!QmsStatus.HoldStatus.HELD.equals(hold.getHoldStatus())
                && !QmsStatus.HoldStatus.PARTIAL_RELEASE.equals(hold.getHoldStatus()))
        {
            throw new ServiceException("当前冻结状态不允许取消：" + hold.getHoldStatus());
        }
        if (!StringUtils.hasText(reason))
        {
            throw new ServiceException("取消冻结必须填写原因");
        }
        BigDecimal released = hold.getReleasedQty() == null ? BigDecimal.ZERO : hold.getReleasedQty();
        BigDecimal remain = hold.getHoldQty().subtract(released);
        String from = hold.getHoldStatus();
        Date now = new Date();
        hold.setHoldStatus(QmsStatus.HoldStatus.CANCELLED);
        hold.setLastReleaseBy(userId);
        hold.setLastReleaseAt(now);
        hold.setUpdatedAt(now);
        holdMapper.updateById(hold);

        Long eventId = insertEvent(hold, QmsStatus.HoldEventType.CANCEL, remain, remain, BigDecimal.ZERO,
                reason, userId, userId, now);
        enqueueHoldEvent(hold, eventId, QmsStatus.EventType.QUALITY_RELEASE, remain, reason);
        statusLogService.log(QmsStatus.BusinessType.HOLD, hold.getId(), from, hold.getHoldStatus(),
                reason, userId);
    }

    private Long insertEvent(QmQualityHold hold, String eventType, BigDecimal eventQty,
            BigDecimal before, BigDecimal after, String reason, Long operatorId,
            Long authorizedBy, Date authorizedAt)
    {
        Long count = eventMapper.selectCount(new LambdaQueryWrapper<QmQualityHoldEvent>()
                .eq(QmQualityHoldEvent::getHoldId, hold.getId()));
        QmQualityHoldEvent event = new QmQualityHoldEvent();
        event.setHoldId(hold.getId());
        event.setEventNo(hold.getHoldNo() + "-" + eventType + "-" + (count + 1));
        event.setEventType(eventType);
        event.setEventQty(eventQty);
        event.setBeforeHeldQty(before);
        event.setAfterHeldQty(after);
        event.setReason(reason);
        event.setOperatorId(operatorId);
        event.setAuthorizedBy(authorizedBy);
        event.setAuthorizedAt(authorizedAt);
        eventMapper.insert(event);
        return event.getId();
    }

    private void enqueueHoldEvent(QmQualityHold hold, Long eventId, String eventType, BigDecimal qty, String reason)
    {
        JSONObject payload = new JSONObject();
        payload.put("schemaVersion", 1);
        payload.put("holdId", String.valueOf(hold.getId()));
        payload.put("holdNo", hold.getHoldNo());
        payload.put("ncrId", hold.getNcrId() == null ? null : String.valueOf(hold.getNcrId()));
        payload.put("eventType", eventType);
        payload.put("inventoryRefType", hold.getInventoryRefType());
        payload.put("inventoryRefId", hold.getInventoryRefId() == null ? null : String.valueOf(hold.getInventoryRefId()));
        payload.put("materialId", hold.getMaterialId() == null ? null : String.valueOf(hold.getMaterialId()));
        payload.put("batchNo", hold.getBatchNo());
        payload.put("warehouseId", hold.getWarehouseId() == null ? null : String.valueOf(hold.getWarehouseId()));
        payload.put("locationId", hold.getLocationId() == null ? null : String.valueOf(hold.getLocationId()));
        payload.put("qty", qty.toPlainString());
        payload.put("holdStatus", hold.getHoldStatus());
        payload.put("reason", reason);
        outboxService.enqueue("QMS:HOLD_EVENT:" + eventId,
                eventType, "QUALITY_HOLD", hold.getId(), payload.toJSONString());
    }
}
