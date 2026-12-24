package com.bory.qms.hold.service.impl;

import java.util.LinkedHashMap;
import com.bory.common.json.BoryJson;
import java.math.BigDecimal;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.qms.constant.QualityStatus;
import com.bory.qms.hold.domain.dto.HoldCreateDTO;
import com.bory.qms.hold.domain.dto.HoldReleaseDTO;
import com.bory.qms.hold.domain.QualityHold;
import com.bory.qms.hold.domain.QualityHoldEvent;
import com.bory.qms.hold.mapper.QualityHoldEventMapper;
import com.bory.qms.hold.mapper.QualityHoldMapper;
import com.bory.qms.noncon.domain.Nonconformance;
import com.bory.qms.noncon.mapper.NonconformanceMapper;
import com.bory.qms.statuslog.service.IStatusLogService;
import com.bory.qms.hold.service.IQualityHoldService;
import com.bory.qms.outbox.service.IQualityOutboxService;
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
    private QualityHoldMapper holdMapper;

    @Autowired
    private QualityHoldEventMapper eventMapper;

    @Autowired
    private NonconformanceMapper ncrMapper;

    @Autowired
    private IStatusLogService statusLogService;

    @Autowired
    private IQualityOutboxService outboxService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<QualityHold> selectPage(Page<QualityHold> page, QualityHold query)
    {
        QualityHold q = query == null ? new QualityHold() : query;
        return holdMapper.selectPage(page, new LambdaQueryWrapper<QualityHold>()
                .like(StringUtils.hasText(q.getHoldNo()), QualityHold::getHoldNo, q.getHoldNo())
                .eq(StringUtils.hasText(q.getHoldStatus()), QualityHold::getHoldStatus, q.getHoldStatus())
                .eq(StringUtils.hasText(q.getHoldScope()), QualityHold::getHoldScope, q.getHoldScope())
                .eq(StringUtils.hasText(q.getInventoryRefType()), QualityHold::getInventoryRefType, q.getInventoryRefType())
                .eq(q.getNcrId() != null, QualityHold::getNcrId, q.getNcrId())
                .eq(q.getMaterialId() != null, QualityHold::getMaterialId, q.getMaterialId())
                .like(StringUtils.hasText(q.getBatchNo()), QualityHold::getBatchNo, q.getBatchNo())
                .eq(q.getWarehouseId() != null, QualityHold::getWarehouseId, q.getWarehouseId())
                .orderByDesc(QualityHold::getCreatedAt)
                .orderByDesc(QualityHold::getId));
    }

    @Override
    public Map<String, Object> detail(Long id)
    {
        QualityHold hold = get(id);
        Map<String, Object> result = new HashMap<>();
        result.put("hold", hold);
        result.put("ncr", hold.getNcrId() == null ? null : ncrMapper.selectById(hold.getNcrId()));
        result.put("events", eventMapper.selectList(new LambdaQueryWrapper<QualityHoldEvent>()
                .eq(QualityHoldEvent::getHoldId, id)
                .orderByAsc(QualityHoldEvent::getCreatedAt)
                .orderByAsc(QualityHoldEvent::getId)));
        return result;
    }

    @Override
    public QualityHold get(Long id)
    {
        QualityHold hold = id == null ? null : holdMapper.selectById(id);
        if (hold == null)
        {
            throw new ServiceException("质量冻结记录不存在：" + id);
        }
        return hold;
    }

    /**
     * 写路径专用的锁定读：表无 version 列、全仓未注册乐观锁拦截器，「累计释放不得超过冻结数量」
     * 这类跨行校验只有建立在锁内重读上才成立（N-216）。
     */
    private QualityHold getForUpdate(Long id)
    {
        QualityHold hold = id == null ? null : holdMapper.selectByIdForUpdate(id);
        if (hold == null)
        {
            throw new ServiceException("质量冻结记录不存在：" + id);
        }
        return hold;
    }

    @Override
    public List<QualityHold> selectByNcr(Long ncrId)
    {
        return holdMapper.selectList(new LambdaQueryWrapper<QualityHold>()
                .eq(QualityHold::getNcrId, ncrId)
                .orderByAsc(QualityHold::getId));
    }

    @Override
    public List<QualityHold> selectActiveByNcr(Long ncrId)
    {
        return holdMapper.selectList(new LambdaQueryWrapper<QualityHold>()
                .eq(QualityHold::getNcrId, ncrId)
                .in(QualityHold::getHoldStatus, QualityStatus.HoldStatus.HELD, QualityStatus.HoldStatus.PARTIAL_RELEASE));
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
        QualityHold hold = new QualityHold();
        hold.setHoldNo(businessCodeService.generate(QualityStatus.CodeRule.HOLD));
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
        hold.setHoldStatus(QualityStatus.HoldStatus.HELD);
        hold.setHoldReason(dto.getHoldReason());
        hold.setHeldBy(userId);
        hold.setHeldAt(new Date());
        holdMapper.insert(hold);

        Long eventId = insertEvent(hold, QualityStatus.HoldEventType.HOLD, hold.getHoldQty(), BigDecimal.ZERO,
                hold.getHoldQty(), dto.getHoldReason(), userId, null, null);
        enqueueHoldEvent(hold, eventId, QualityStatus.EventType.QUALITY_HOLD, hold.getHoldQty(), dto.getHoldReason());
        if (hold.getNcrId() != null)
        {
            statusLogService.log(QualityStatus.BusinessType.HOLD, hold.getId(), null, hold.getHoldStatus(),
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
        else if (QualityStatus.SourceType.PO_RECEIPT.equals(ncr.getSourceType()))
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
        QualityHold hold = getForUpdate(dto.getHoldId());
        if (!QualityStatus.HoldStatus.HELD.equals(hold.getHoldStatus())
                && !QualityStatus.HoldStatus.PARTIAL_RELEASE.equals(hold.getHoldStatus()))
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
                ? QualityStatus.HoldStatus.RELEASED : QualityStatus.HoldStatus.PARTIAL_RELEASE);
        hold.setLastReleaseBy(userId);
        hold.setLastReleaseAt(now);
        hold.setUpdatedAt(now);
        if (holdMapper.update(null, new LambdaUpdateWrapper<QualityHold>()
                .eq(QualityHold::getId, hold.getId())
                .eq(QualityHold::getHoldStatus, from)
                .eq(QualityHold::getReleasedQty, released)
                .set(QualityHold::getReleasedQty, afterReleased)
                .set(QualityHold::getHoldStatus, hold.getHoldStatus())
                .set(QualityHold::getLastReleaseBy, userId)
                .set(QualityHold::getLastReleaseAt, now)
                .set(QualityHold::getUpdatedAt, now)) != 1)
        {
            throw new ServiceException("冻结记录已被他人变更，请刷新后重试：" + hold.getHoldNo());
        }

        Long eventId = insertEvent(hold, QualityStatus.HoldEventType.RELEASE, dto.getReleaseQty(), beforeRemain,
                afterRemain, dto.getReason(), userId, userId, now);
        enqueueHoldEvent(hold, eventId, QualityStatus.EventType.QUALITY_RELEASE, dto.getReleaseQty(), dto.getReason());
        statusLogService.log(QualityStatus.BusinessType.HOLD, hold.getId(), from, hold.getHoldStatus(),
                dto.getReason(), userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long holdId, String reason, Long userId)
    {
        QualityHold hold = getForUpdate(holdId);
        if (!QualityStatus.HoldStatus.HELD.equals(hold.getHoldStatus())
                && !QualityStatus.HoldStatus.PARTIAL_RELEASE.equals(hold.getHoldStatus()))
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
        hold.setHoldStatus(QualityStatus.HoldStatus.CANCELLED);
        hold.setLastReleaseBy(userId);
        hold.setLastReleaseAt(now);
        hold.setUpdatedAt(now);
        if (holdMapper.update(null, new LambdaUpdateWrapper<QualityHold>()
                .eq(QualityHold::getId, hold.getId())
                .eq(QualityHold::getHoldStatus, from)
                .eq(QualityHold::getReleasedQty, released)
                .set(QualityHold::getHoldStatus, QualityStatus.HoldStatus.CANCELLED)
                .set(QualityHold::getLastReleaseBy, userId)
                .set(QualityHold::getLastReleaseAt, now)
                .set(QualityHold::getUpdatedAt, now)) != 1)
        {
            throw new ServiceException("冻结记录已被他人变更，请刷新后重试：" + hold.getHoldNo());
        }

        Long eventId = insertEvent(hold, QualityStatus.HoldEventType.CANCEL, remain, remain, BigDecimal.ZERO,
                reason, userId, userId, now);
        enqueueHoldEvent(hold, eventId, QualityStatus.EventType.QUALITY_RELEASE, remain, reason);
        statusLogService.log(QualityStatus.BusinessType.HOLD, hold.getId(), from, hold.getHoldStatus(),
                reason, userId);
    }

    private Long insertEvent(QualityHold hold, String eventType, BigDecimal eventQty,
            BigDecimal before, BigDecimal after, String reason, Long operatorId,
            Long authorizedBy, Date authorizedAt)
    {
        Long count = eventMapper.selectCount(new LambdaQueryWrapper<QualityHoldEvent>()
                .eq(QualityHoldEvent::getHoldId, hold.getId()));
        QualityHoldEvent event = new QualityHoldEvent();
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

    private void enqueueHoldEvent(QualityHold hold, Long eventId, String eventType, BigDecimal qty, String reason)
    {
        Map<String, Object> payload = new LinkedHashMap<>();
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
                eventType, "QUALITY_HOLD", hold.getId(), BoryJson.wire().toJson(payload));
    }
}
