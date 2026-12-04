package com.bory.outsource.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.outsource.domain.OsAlertLog;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderMaterial;
import com.bory.outsource.domain.OsOrderMold;
import com.bory.outsource.domain.support.OutsourceOrderRules;
import com.bory.outsource.mapper.OsAlertLogMapper;
import com.bory.outsource.mapper.OsOrderMapper;
import com.bory.outsource.mapper.OsOrderMaterialMapper;
import com.bory.outsource.mapper.OsOrderMoldMapper;
import com.bory.outsource.service.IOutsourceAlertService;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 委外预警服务实现。
 * <p>每日巡检按五类规则计算当前告警 key 集合：命中则 upsert（新建/重开/不动），
 * 同类 UNHANDLED 但 key 已不在集合的预警自动 CLOSED。alert_key 唯一键兜底并发。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class OutsourceAlertServiceImpl implements IOutsourceAlertService
{
    private static final String RULE_ALERT = "OUTSOURCE_ALERT";

    private static final String TYPE_DELIVERY_OVERDUE = "DELIVERY_OVERDUE";

    private static final String TYPE_DELIVERY_DUE = "DELIVERY_DUE";

    private static final String TYPE_MATERIAL_SHORTAGE = "MATERIAL_SHORTAGE";

    private static final String TYPE_OVER_LOSS = "OVER_LOSS";

    private static final String TYPE_MOLD_LIFE = "MOLD_LIFE";

    private static final String LEVEL_WARN = "WARN";

    private static final String LEVEL_ERROR = "ERROR";

    private static final String HANDLE_UNHANDLED = "UNHANDLED";

    private static final String HANDLE_HANDLED = "HANDLED";

    private static final String HANDLE_CLOSED = "CLOSED";

    private static final String SUPPLY_COMPANY = "COMPANY";

    private static final String OPERATOR_SYSTEM = "SYSTEM";

    private static final int DUE_DAYS = 3;

    private static final int SHORTAGE_WINDOW_DAYS = 7;

    private static final int MESSAGE_MAX_LEN = 500;

    @Autowired
    private OsAlertLogMapper alertLogMapper;

    @Autowired
    private OsOrderMapper orderMapper;

    @Autowired
    private OsOrderMaterialMapper orderMaterialMapper;

    @Autowired
    private OsOrderMoldMapper orderMoldMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<OsAlertLog> selectAlertPage(Page<OsAlertLog> page, OsAlertLog query)
    {
        OsAlertLog q = query == null ? new OsAlertLog() : query;
        LambdaQueryWrapper<OsAlertLog> wrapper = new LambdaQueryWrapper<OsAlertLog>()
                .eq(q.getOrderId() != null, OsAlertLog::getOrderId, q.getOrderId())
                .eq(StringUtils.hasText(q.getHandleStatus()), OsAlertLog::getHandleStatus, q.getHandleStatus())
                .eq(StringUtils.hasText(q.getAlertType()), OsAlertLog::getAlertType, q.getAlertType());
        Map<String, Object> params = q.getParams();
        Date begin = toDateSafely(params.get("beginTime"));
        Date end = toDateSafely(params.get("endTime"));
        if (begin != null)
        {
            wrapper.ge(OsAlertLog::getAlertDate, toLocalDate(begin));
        }
        if (end != null)
        {
            wrapper.lt(OsAlertLog::getAlertDate, toLocalDate(end).plusDays(1));
        }
        wrapper.orderByDesc(OsAlertLog::getAlertDate)
                .orderByDesc(OsAlertLog::getGmtCreate)
                .orderByDesc(OsAlertLog::getId);
        return alertLogMapper.selectPage(page, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleAlert(Long id, String operator)
    {
        OsAlertLog alert = id == null ? null : alertLogMapper.selectByIdForUpdate(id);
        if (alert == null)
        {
            throw new ServiceException("OS_ALERT_NOT_FOUND: 预警不存在");
        }
        if (!HANDLE_UNHANDLED.equals(alert.getHandleStatus()))
        {
            throw new ServiceException("OS_ALERT_STATUS_INVALID: 仅未处理预警允许人工处理");
        }
        OsAlertLog update = new OsAlertLog();
        update.setId(alert.getId());
        update.setHandleStatus(HANDLE_HANDLED);
        update.setHandledBy(operator);
        update.setHandledTime(new Date());
        update.setUpdateBy(operator);
        alertLogMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void monitor()
    {
        LocalDate today = LocalDate.now();
        monitorDeliveryOverdue(today);
        monitorDeliveryDue(today);
        monitorMaterialShortage(today);
        monitorOverLoss(today);
        monitorMoldLife(today);
    }

    /**
     * 交付逾期：预计交付日已过且订单未完成/结案/取消。
     */
    private void monitorDeliveryOverdue(LocalDate today)
    {
        List<OsOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<OsOrder>()
                .isNotNull(OsOrder::getExpectedDate)
                .lt(OsOrder::getExpectedDate, today)
                .notIn(OsOrder::getOrderStatus, OutsourceOrderRules.STATUS_COMPLETED,
                        OutsourceOrderRules.STATUS_CLOSED, OutsourceOrderRules.STATUS_CANCELLED));
        applyDeliveryAlerts(orders, TYPE_DELIVERY_OVERDUE, LEVEL_ERROR, "交付已逾期", today);
    }

    /**
     * 交付临近：预计交付日等于 today+3 且订单未完成/结案/取消。
     */
    private void monitorDeliveryDue(LocalDate today)
    {
        List<OsOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<OsOrder>()
                .isNotNull(OsOrder::getExpectedDate)
                .eq(OsOrder::getExpectedDate, today.plusDays(DUE_DAYS))
                .notIn(OsOrder::getOrderStatus, OutsourceOrderRules.STATUS_COMPLETED,
                        OutsourceOrderRules.STATUS_CLOSED, OutsourceOrderRules.STATUS_CANCELLED));
        applyDeliveryAlerts(orders, TYPE_DELIVERY_DUE, LEVEL_WARN, DUE_DAYS + " 天内到期", today);
    }

    private void applyDeliveryAlerts(List<OsOrder> orders, String alertType, String level, String label,
            LocalDate today)
    {
        Set<String> activeKeys = new HashSet<>();
        for (OsOrder order : orders)
        {
            String key = order.getId() + ":" + alertType + ":" + order.getId();
            upsert(alertType, level, key, order.getId(), null, order.getSupplierId(),
                    "订单[" + orderLabel(order) + "]计划交付 " + order.getExpectedDate() + "，" + label, today);
            activeKeys.add(key);
        }
        closeStale(alertType, activeKeys);
    }

    /**
     * 缺料：执行中订单且 7 天内到期，COMPANY 供料行已发量小于计划量。
     */
    private void monitorMaterialShortage(LocalDate today)
    {
        List<OsOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<OsOrder>()
                .eq(OsOrder::getOrderStatus, OutsourceOrderRules.STATUS_IN_PROGRESS)
                .isNotNull(OsOrder::getExpectedDate)
                .le(OsOrder::getExpectedDate, today.plusDays(SHORTAGE_WINDOW_DAYS)));
        Set<String> activeKeys = new HashSet<>();
        for (OsOrder order : orders)
        {
            List<OsOrderMaterial> shorts = orderMaterialMapper.selectList(
                    new LambdaQueryWrapper<OsOrderMaterial>()
                            .eq(OsOrderMaterial::getOrderId, order.getId())
                            .eq(OsOrderMaterial::getSupplyMode, SUPPLY_COMPANY)
                            .apply("issued_qty < plan_qty")
                            .orderByAsc(OsOrderMaterial::getLineNo)
                            .orderByAsc(OsOrderMaterial::getId));
            for (OsOrderMaterial material : shorts)
            {
                String key = order.getId() + ":" + TYPE_MATERIAL_SHORTAGE + ":" + material.getId();
                upsert(TYPE_MATERIAL_SHORTAGE, LEVEL_WARN, key, order.getId(), material.getOrderDetailId(),
                        order.getSupplierId(),
                        "订单[" + orderLabel(order) + "]用料第 " + material.getLineNo() + " 行["
                                + materialLabel(material) + "]缺料：已发 "
                                + nz(material.getIssuedQty()).toPlainString() + "/计划 "
                                + nz(material.getPlanQty()).toPlainString(),
                        today);
                activeKeys.add(key);
            }
        }
        closeStale(TYPE_MATERIAL_SHORTAGE, activeKeys);
    }

    /**
     * 超损：任意用料行已耗量超过计划量（计划量已含损耗率）。
     */
    private void monitorOverLoss(LocalDate today)
    {
        List<OsOrderMaterial> rows = orderMaterialMapper.selectList(new LambdaQueryWrapper<OsOrderMaterial>()
                .apply("consumed_qty > plan_qty")
                .orderByAsc(OsOrderMaterial::getOrderId)
                .orderByAsc(OsOrderMaterial::getLineNo));
        Map<Long, OsOrder> orders = loadOrders(rows);
        Set<String> activeKeys = new HashSet<>();
        for (OsOrderMaterial material : rows)
        {
            OsOrder order = orders.get(material.getOrderId());
            // 已结案/已取消订单不再续挂超损预警；key 不进入集合后由 closeStale 自动关单
            if (order != null && isTerminal(order.getOrderStatus()))
            {
                continue;
            }
            String key = material.getOrderId() + ":" + TYPE_OVER_LOSS + ":" + material.getId();
            upsert(TYPE_OVER_LOSS, LEVEL_ERROR, key, material.getOrderId(), material.getOrderDetailId(),
                    order == null ? null : order.getSupplierId(),
                    "订单[" + orderLabel(order, material.getOrderId()) + "]用料第 " + material.getLineNo() + " 行["
                            + materialLabel(material) + "]超损：已耗 "
                            + nz(material.getConsumedQty()).toPlainString() + "/计划 "
                            + nz(material.getPlanQty()).toPlainString(),
                    today);
            activeKeys.add(key);
        }
        closeStale(TYPE_OVER_LOSS, activeKeys);
    }

    /**
     * 模具寿命：寿命模次大于 0 且累计模次已达/超寿命。
     */
    private void monitorMoldLife(LocalDate today)
    {
        List<OsOrderMold> molds = orderMoldMapper.selectList(new LambdaQueryWrapper<OsOrderMold>()
                .gt(OsOrderMold::getLifeShots, 0)
                .apply("accumulated_shots >= life_shots")
                .orderByAsc(OsOrderMold::getOrderId)
                .orderByAsc(OsOrderMold::getId));
        Map<Long, OsOrder> orders = loadOrdersByMolds(molds);
        Set<String> activeKeys = new HashSet<>();
        for (OsOrderMold mold : molds)
        {
            OsOrder order = orders.get(mold.getOrderId());
            // 结案不校验寿命，已结案/已取消订单的寿命预警必须在下一轮自动消警
            if (order != null && isTerminal(order.getOrderStatus()))
            {
                continue;
            }
            String key = mold.getOrderId() + ":" + TYPE_MOLD_LIFE + ":" + mold.getId();
            upsert(TYPE_MOLD_LIFE, LEVEL_ERROR, key, mold.getOrderId(), mold.getOrderDetailId(),
                    order == null ? null : order.getSupplierId(),
                    "订单[" + orderLabel(order, mold.getOrderId()) + "]模具["
                            + (StringUtils.hasText(mold.getAssetCode()) ? mold.getAssetCode()
                                    : String.valueOf(mold.getId()))
                            + "]累计模次 " + nz(mold.getAccumulatedShots()) + " 已达寿命 "
                            + mold.getLifeShots(),
                    today);
            activeKeys.add(key);
        }
        closeStale(TYPE_MOLD_LIFE, activeKeys);
    }

    /**
     * 预警 upsert：不存在新建；已关闭重开并刷新级别/消息/日期；未关闭不动。
     */
    private void upsert(String type, String level, String key, Long orderId, Long detailId, Long supplierId,
            String message, LocalDate date)
    {
        String safeMessage = truncate(message);
        OsAlertLog existing = alertLogMapper.selectByAlertKey(key);
        if (existing == null)
        {
            OsAlertLog alert = new OsAlertLog();
            alert.setAlertNo(businessCodeService.generate(RULE_ALERT));
            alert.setAlertType(type);
            alert.setAlertLevel(level);
            alert.setAlertKey(key);
            alert.setOrderId(orderId);
            alert.setOrderDetailId(detailId);
            alert.setSupplierId(supplierId);
            alert.setAlertMessage(safeMessage);
            alert.setAlertDate(date);
            alert.setHandleStatus(HANDLE_UNHANDLED);
            alert.setCreateBy(OPERATOR_SYSTEM);
            alert.setUpdateBy(OPERATOR_SYSTEM);
            try
            {
                alertLogMapper.insert(alert);
            }
            catch (DuplicateKeyException e)
            {
                // 仅消化 uk_os_alert_key 并发冲突；alert_no 撞号必须显式失败，避免静默丢预警。
                // 重查必须用当前读：RR 快照下普通 SELECT 看不到并发方已提交的行，会把整次巡检打成回滚
                OsAlertLog concurrent = alertLogMapper.selectByAlertKeyForUpdate(key);
                if (concurrent == null)
                {
                    throw e;
                }
                if (HANDLE_CLOSED.equals(concurrent.getHandleStatus()))
                {
                    reopen(concurrent.getId(), level, safeMessage, date);
                }
            }
            return;
        }
        if (HANDLE_CLOSED.equals(existing.getHandleStatus()))
        {
            reopen(existing.getId(), level, safeMessage, date);
        }
    }

    /**
     * 重开已关闭预警：刷新级别/消息/日期，清空上次处理痕迹。
     */
    private void reopen(Long id, String level, String message, LocalDate date)
    {
        alertLogMapper.update(null, new LambdaUpdateWrapper<OsAlertLog>()
                .eq(OsAlertLog::getId, id)
                .eq(OsAlertLog::getHandleStatus, HANDLE_CLOSED)
                .set(OsAlertLog::getAlertLevel, level)
                .set(OsAlertLog::getAlertMessage, message)
                .set(OsAlertLog::getAlertDate, date)
                .set(OsAlertLog::getHandleStatus, HANDLE_UNHANDLED)
                .set(OsAlertLog::getHandledBy, null)
                .set(OsAlertLog::getHandledTime, null)
                .set(OsAlertLog::getUpdateBy, OPERATOR_SYSTEM)
                .set(OsAlertLog::getGmtModified, new Date()));
    }

    /**
     * 自动消警：同类 UNHANDLED 中 key 已不在当前集合的置 CLOSED。
     */
    private void closeStale(String alertType, Set<String> activeKeys)
    {
        List<OsAlertLog> actives = alertLogMapper.selectActiveByType(alertType);
        if (actives == null)
        {
            return;
        }
        for (OsAlertLog alert : actives)
        {
            if (activeKeys.contains(alert.getAlertKey()))
            {
                continue;
            }
            // 带 UNHANDLED 前置条件：巡检快照后人工已置 HANDLED 的行影响 0 行，不覆盖处理意图
            alertLogMapper.update(null, new LambdaUpdateWrapper<OsAlertLog>()
                    .eq(OsAlertLog::getId, alert.getId())
                    .eq(OsAlertLog::getHandleStatus, HANDLE_UNHANDLED)
                    .set(OsAlertLog::getHandleStatus, HANDLE_CLOSED)
                    .set(OsAlertLog::getUpdateBy, OPERATOR_SYSTEM)
                    .set(OsAlertLog::getGmtModified, new Date()));
        }
    }

    private Map<Long, OsOrder> loadOrders(List<OsOrderMaterial> materials)
    {
        Set<Long> orderIds = new LinkedHashSet<>();
        for (OsOrderMaterial material : materials)
        {
            if (material.getOrderId() != null)
            {
                orderIds.add(material.getOrderId());
            }
        }
        Map<Long, OsOrder> result = new HashMap<>();
        if (orderIds.isEmpty())
        {
            return result;
        }
        for (OsOrder order : orderMapper.selectBatchIds(orderIds))
        {
            result.put(order.getId(), order);
        }
        return result;
    }

    private Map<Long, OsOrder> loadOrdersByMolds(List<OsOrderMold> molds)
    {
        Set<Long> orderIds = new LinkedHashSet<>();
        for (OsOrderMold mold : molds)
        {
            if (mold.getOrderId() != null)
            {
                orderIds.add(mold.getOrderId());
            }
        }
        Map<Long, OsOrder> result = new HashMap<>();
        if (orderIds.isEmpty())
        {
            return result;
        }
        for (OsOrder order : orderMapper.selectBatchIds(orderIds))
        {
            result.put(order.getId(), order);
        }
        return result;
    }

    private static boolean isTerminal(String orderStatus)
    {
        return OutsourceOrderRules.STATUS_CLOSED.equals(orderStatus)
                || OutsourceOrderRules.STATUS_CANCELLED.equals(orderStatus);
    }

    private static String orderLabel(OsOrder order)
    {
        return order == null ? "" : orderLabel(order, order.getId());
    }

    private static String orderLabel(OsOrder order, Long fallbackId)
    {
        if (order != null && StringUtils.hasText(order.getOrderNo()))
        {
            return order.getOrderNo();
        }
        return fallbackId == null ? "" : String.valueOf(fallbackId);
    }

    private static String materialLabel(OsOrderMaterial material)
    {
        return StringUtils.hasText(material.getMaterialCode()) ? material.getMaterialCode()
                : String.valueOf(material.getId());
    }

    private static int nz(Integer value)
    {
        return value == null ? 0 : value;
    }

    private static BigDecimal nz(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String truncate(String message)
    {
        if (message == null || message.length() <= MESSAGE_MAX_LEN)
        {
            return message;
        }
        return message.substring(0, MESSAGE_MAX_LEN);
    }

    private static LocalDate toLocalDate(Date date)
    {
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private static Date toDateSafely(Object value)
    {
        if (value == null)
        {
            return null;
        }
        if (value instanceof Date)
        {
            return (Date) value;
        }
        return DateUtils.parseDate(value);
    }
}
