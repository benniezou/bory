package com.bory.inventory.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryReservation;
import com.bory.inventory.domain.dto.ReserveCommand;
import com.bory.inventory.mapper.InventoryReservationMapper;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.inventory.service.IInventoryReservationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 库存预占服务实现
 * <p>
 * 预占/释放的余额改写全部委托 IInventoryPostingService，本服务只做参数收敛与列表查询。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@Service
public class InventoryReservationServiceImpl implements IInventoryReservationService
{
    @Autowired
    private InventoryReservationMapper reservationMapper;

    @Autowired
    private IInventoryPostingService postingService;

    @Override
    public IPage<InventoryReservation> selectReservationPage(Page<InventoryReservation> page,
                                                             InventoryReservation query)
    {
        InventoryReservation q = query == null ? new InventoryReservation() : query;
        LambdaQueryWrapper<InventoryReservation> wrapper = new LambdaQueryWrapper<InventoryReservation>()
                .like(StringUtils.hasText(q.getReservationNo()), InventoryReservation::getReservationNo,
                        q.getReservationNo())
                .like(StringUtils.hasText(q.getSourceDocNo()), InventoryReservation::getSourceDocNo,
                        q.getSourceDocNo())
                .eq(StringUtils.hasText(q.getSourceDocType()), InventoryReservation::getSourceDocType,
                        q.getSourceDocType())
                .eq(StringUtils.hasText(q.getStatus()), InventoryReservation::getStatus, q.getStatus())
                .eq(q.getMaterialId() != null, InventoryReservation::getMaterialId, q.getMaterialId())
                .eq(q.getWarehouseSiteId() != null, InventoryReservation::getWarehouseSiteId,
                        q.getWarehouseSiteId())
                .eq(q.getBalanceId() != null, InventoryReservation::getBalanceId, q.getBalanceId())
                .orderByDesc(InventoryReservation::getGmtCreate)
                .orderByDesc(InventoryReservation::getId);
        return reservationMapper.selectPage(page, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public InventoryReservation reserve(ReserveCommand command, String operator)
    {
        if (command == null)
        {
            throw new ServiceException("预占参数不能为空");
        }
        command.setOperator(operator);
        return postingService.reserve(command);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void release(Long id, String operator)
    {
        postingService.releaseReservation(id, operator);
    }
}
