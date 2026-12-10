package com.bory.fms.service.impl;

import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.StringUtils;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmCashFlowItem;
import com.bory.fms.domain.FmGlVoucherLine;
import com.bory.fms.mapper.FmCashFlowItemMapper;
import com.bory.fms.mapper.FmGlVoucherLineMapper;
import com.bory.fms.service.IFmCashFlowItemService;
import com.bory.fms.support.FmsAuditSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FmCashFlowItemServiceImpl implements IFmCashFlowItemService
{
    private final FmCashFlowItemMapper cashFlowItemMapper;
    private final FmGlVoucherLineMapper voucherLineMapper;

    public FmCashFlowItemServiceImpl(FmCashFlowItemMapper cashFlowItemMapper,
            FmGlVoucherLineMapper voucherLineMapper)
    {
        this.cashFlowItemMapper = cashFlowItemMapper;
        this.voucherLineMapper = voucherLineMapper;
    }

    @Override
    public List<FmCashFlowItem> selectEnabledList()
    {
        return cashFlowItemMapper.selectList(new LambdaQueryWrapper<FmCashFlowItem>()
                .eq(FmCashFlowItem::getEnabled, 1)
                .orderByAsc(FmCashFlowItem::getItemCode));
    }

    @Override
    public IPage<FmCashFlowItem> selectPage(Page<FmCashFlowItem> page, FmCashFlowItem query)
    {
        LambdaQueryWrapper<FmCashFlowItem> wrapper = new LambdaQueryWrapper<FmCashFlowItem>()
                .like(StringUtils.isNotEmpty(query.getItemCode()), FmCashFlowItem::getItemCode, query.getItemCode())
                .like(StringUtils.isNotEmpty(query.getItemName()), FmCashFlowItem::getItemName, query.getItemName())
                .eq(StringUtils.isNotEmpty(query.getCashFlowCategory()), FmCashFlowItem::getCashFlowCategory,
                        query.getCashFlowCategory())
                .eq(StringUtils.isNotEmpty(query.getDirection()), FmCashFlowItem::getDirection, query.getDirection())
                .eq(query.getEnabled() != null, FmCashFlowItem::getEnabled, query.getEnabled())
                .orderByAsc(FmCashFlowItem::getItemCode);
        return cashFlowItemMapper.selectPage(page, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(FmCashFlowItem item)
    {
        validate(item, null);
        item.setId(null);
        item.setIsDeleted(0);
        FmsAuditSupport.stampCreate(item);
        cashFlowItemMapper.insert(item);
        return item.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(FmCashFlowItem item)
    {
        if (item == null || item.getId() == null)
        {
            throw new ServiceException("现金流量项目主键不能为空");
        }
        OptimisticLockUtils.requireVersion(item.getVersion(), "现金流量项目");
        if (cashFlowItemMapper.selectById(item.getId()) == null)
        {
            throw new ServiceException("现金流量项目不存在或已被删除");
        }
        validate(item, item.getId());
        FmsAuditSupport.stampUpdate(item);
        OptimisticLockUtils.checkUpdated(cashFlowItemMapper.updateById(item), "现金流量项目");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id)
    {
        FmCashFlowItem item = id == null ? null : cashFlowItemMapper.selectById(id);
        if (item == null)
        {
            return;
        }
        Long used = voucherLineMapper.selectCount(new LambdaQueryWrapper<FmGlVoucherLine>()
                .eq(FmGlVoucherLine::getCashFlowItemId, id));
        if (used != null && used > 0)
        {
            throw new ServiceException(String.format("现金流量项目【%s】已被凭证分录引用，不能删除，可改为停用",
                    item.getItemName()));
        }
        cashFlowItemMapper.deleteById(id);
    }

    private void validate(FmCashFlowItem item, Long excludeId)
    {
        if (StringUtils.isEmpty(item.getItemCode()))
        {
            throw new ServiceException("项目编码不能为空");
        }
        if (StringUtils.isEmpty(item.getItemName()))
        {
            throw new ServiceException("项目名称不能为空");
        }
        if (!FmsConstants.CASH_FLOW_CATEGORIES.contains(item.getCashFlowCategory()))
        {
            throw new ServiceException("现金流量类别只能是 OPERATING / INVESTING / FINANCING");
        }
        if (!FmsConstants.CASH_FLOW_DIRECTIONS.contains(item.getDirection()))
        {
            throw new ServiceException("现金流量方向只能是 INFLOW / OUTFLOW");
        }
        Long duplicated = cashFlowItemMapper.selectCount(new LambdaQueryWrapper<FmCashFlowItem>()
                .eq(FmCashFlowItem::getItemCode, item.getItemCode().trim())
                .ne(excludeId != null, FmCashFlowItem::getId, excludeId));
        if (duplicated != null && duplicated > 0)
        {
            throw new ServiceException(String.format("现金流量项目编码【%s】已存在", item.getItemCode()));
        }
        item.setItemCode(item.getItemCode().trim());
    }
}
