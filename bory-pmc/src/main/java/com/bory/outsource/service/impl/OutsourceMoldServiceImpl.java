package com.bory.outsource.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.outsource.domain.OsMoldTransfer;
import com.bory.outsource.domain.OsOrderMold;
import com.bory.outsource.domain.dto.OsMoldTransferDTO;
import com.bory.outsource.mapper.OsMoldTransferMapper;
import com.bory.outsource.mapper.OsOrderMoldMapper;
import com.bory.outsource.service.IOutsourceMoldService;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.Map;

/**
 * 委外模具流转服务实现。
 * <p>借出/归还都以订单模具行锁为串行化点：先锁 os_order_mold，再读最新流水，
 * 保证同一模具不会并发产生两笔未归还 OUT。流转单只追加、不修改。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class OutsourceMoldServiceImpl implements IOutsourceMoldService
{
    private static final String RULE_TRANSFER = "OUTSOURCE_MOLD";

    private static final String TRANSFER_OUT = "OUT";

    private static final String TRANSFER_RETURN = "RETURN";

    private static final String MOLD_OWNER_COMPANY = "COMPANY";

    private static final String MOLD_AT_COMPANY = "AT_COMPANY";

    private static final String MOLD_AT_SUPPLIER = "AT_SUPPLIER";

    private static final String MOLD_RETURNED = "RETURNED";

    @Autowired
    private OsMoldTransferMapper moldTransferMapper;

    @Autowired
    private OsOrderMoldMapper orderMoldMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<OsMoldTransfer> selectTransferPage(Page<OsMoldTransfer> page, OsMoldTransfer query)
    {
        OsMoldTransfer q = query == null ? new OsMoldTransfer() : query;
        LambdaQueryWrapper<OsMoldTransfer> wrapper = new LambdaQueryWrapper<OsMoldTransfer>()
                .eq(q.getOrderId() != null, OsMoldTransfer::getOrderId, q.getOrderId())
                .eq(StringUtils.hasText(q.getTransferType()), OsMoldTransfer::getTransferType,
                        q.getTransferType());
        Map<String, Object> params = q.getParams();
        Date begin = toDateSafely(params.get("beginTime"));
        Date end = toDateSafely(params.get("endTime"));
        if (begin != null)
        {
            wrapper.ge(OsMoldTransfer::getTransferDate, toLocalDate(begin));
        }
        if (end != null)
        {
            wrapper.lt(OsMoldTransfer::getTransferDate, toLocalDate(end).plusDays(1));
        }
        wrapper.orderByDesc(OsMoldTransfer::getTransferDate)
                .orderByDesc(OsMoldTransfer::getGmtCreate)
                .orderByDesc(OsMoldTransfer::getId);
        return moldTransferMapper.selectPage(page, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long transferOut(OsMoldTransferDTO dto, String operator)
    {
        if (dto == null || dto.getOrderMoldId() == null)
        {
            throw new ServiceException("OS_MOLD_TRANSFER_MOLD_REQUIRED: 借出必须指定订单模具");
        }
        OsOrderMold mold = orderMoldMapper.selectByIdForUpdate(dto.getOrderMoldId());
        if (mold == null)
        {
            throw new ServiceException("OS_MOLD_TRANSFER_MOLD_NOT_FOUND: 订单模具不存在或已删除");
        }
        if (!MOLD_OWNER_COMPANY.equals(mold.getMoldOwner()))
        {
            throw new ServiceException("OS_MOLD_TRANSFER_OWNER_INVALID: 仅企业所有的模具允许借出");
        }
        if (!MOLD_AT_COMPANY.equals(mold.getMoldStatus()) && !MOLD_RETURNED.equals(mold.getMoldStatus()))
        {
            throw new ServiceException("OS_MOLD_TRANSFER_STATUS_INVALID: 模具当前状态不允许借出（仅本厂或已归还）");
        }
        OsMoldTransfer latest = selectLatestTransfer(mold.getId());
        if (latest != null && TRANSFER_OUT.equals(latest.getTransferType()))
        {
            throw new ServiceException("OS_MOLD_TRANSFER_ALREADY_OUT: 模具存在未归还的借出流水，不能重复借出");
        }

        OsMoldTransfer transfer = new OsMoldTransfer();
        transfer.setTransferNo(businessCodeService.generate(RULE_TRANSFER));
        transfer.setOrderId(mold.getOrderId());
        transfer.setOrderMoldId(mold.getId());
        transfer.setAssetId(mold.getAssetId());
        transfer.setTransferType(TRANSFER_OUT);
        transfer.setTransferDate(dto.getTransferDate() == null ? LocalDate.now() : dto.getTransferDate());
        transfer.setShotsBefore(mold.getAccumulatedShots() == null ? 0 : mold.getAccumulatedShots());
        transfer.setReceiver(dto.getReceiver());
        transfer.setHandleBy(operator);
        transfer.setCreateBy(operator);
        transfer.setUpdateBy(operator);
        moldTransferMapper.insert(transfer);

        OsOrderMold update = new OsOrderMold();
        update.setId(mold.getId());
        update.setMoldStatus(MOLD_AT_SUPPLIER);
        update.setUpdateBy(operator);
        orderMoldMapper.updateById(update);
        return transfer.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void returnBack(Long transferId, String operator)
    {
        OsMoldTransfer out = transferId == null ? null : moldTransferMapper.selectById(transferId);
        if (out == null || !TRANSFER_OUT.equals(out.getTransferType()))
        {
            throw new ServiceException("OS_MOLD_TRANSFER_OUT_NOT_FOUND: 借出流水不存在或不是借出单");
        }
        OsOrderMold mold = orderMoldMapper.selectByIdForUpdate(out.getOrderMoldId());
        if (mold == null)
        {
            throw new ServiceException("OS_MOLD_TRANSFER_MOLD_NOT_FOUND: 订单模具不存在或已删除");
        }
        if (!MOLD_AT_SUPPLIER.equals(mold.getMoldStatus()))
        {
            throw new ServiceException("OS_MOLD_TRANSFER_STATUS_INVALID: 模具不在供应商处，无法归还");
        }
        OsMoldTransfer latest = selectLatestTransfer(mold.getId());
        if (latest == null || !out.getId().equals(latest.getId()))
        {
            throw new ServiceException("OS_MOLD_TRANSFER_NOT_LATEST: 只能归还该模具最新一笔未归还的借出流水");
        }

        int shotsBefore = out.getShotsBefore() == null ? 0 : out.getShotsBefore();
        int accumulated = mold.getAccumulatedShots() == null ? 0 : mold.getAccumulatedShots();
        int shotsAfter = Math.max(accumulated, shotsBefore);
        OsMoldTransfer back = new OsMoldTransfer();
        back.setTransferNo(businessCodeService.generate(RULE_TRANSFER));
        back.setOrderId(out.getOrderId());
        back.setOrderMoldId(out.getOrderMoldId());
        back.setAssetId(out.getAssetId());
        back.setTransferType(TRANSFER_RETURN);
        back.setTransferDate(LocalDate.now());
        back.setShotsBefore(shotsBefore);
        back.setShotsAfter(shotsAfter);
        back.setHandleBy(operator);
        back.setCreateBy(operator);
        back.setUpdateBy(operator);
        moldTransferMapper.insert(back);

        OsOrderMold update = new OsOrderMold();
        update.setId(mold.getId());
        update.setMoldStatus(MOLD_RETURNED);
        update.setUpdateBy(operator);
        orderMoldMapper.updateById(update);
    }

    /**
     * 取模具最新一笔流转（按雪花 ID 倒序，等同时间倒序）。
     */
    private OsMoldTransfer selectLatestTransfer(Long orderMoldId)
    {
        return moldTransferMapper.selectOne(new LambdaQueryWrapper<OsMoldTransfer>()
                .eq(OsMoldTransfer::getOrderMoldId, orderMoldId)
                .orderByDesc(OsMoldTransfer::getId)
                .last("LIMIT 1"));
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
