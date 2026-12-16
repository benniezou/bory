package com.bory.fms.base.service.impl;

import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.StringUtils;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.base.domain.CashFlowItem;
import com.bory.fms.gl.domain.GlVoucherLine;
import com.bory.fms.base.mapper.CashFlowItemMapper;
import com.bory.fms.gl.mapper.GlVoucherLineMapper;
import com.bory.fms.base.service.ICashFlowItemService;
import com.bory.fms.support.AuditSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CashFlowItemServiceImpl implements ICashFlowItemService
{
    private final CashFlowItemMapper cashFlowItemMapper;
    private final GlVoucherLineMapper voucherLineMapper;

    public CashFlowItemServiceImpl(CashFlowItemMapper cashFlowItemMapper,
            GlVoucherLineMapper voucherLineMapper)
    {
        this.cashFlowItemMapper = cashFlowItemMapper;
        this.voucherLineMapper = voucherLineMapper;
    }

    @Override
    public List<CashFlowItem> selectEnabledList()
    {
        return cashFlowItemMapper.selectList(new LambdaQueryWrapper<CashFlowItem>()
                .eq(CashFlowItem::getEnabled, 1)
                .orderByAsc(CashFlowItem::getItemCode));
    }

    @Override
    public IPage<CashFlowItem> selectPage(Page<CashFlowItem> page, CashFlowItem query)
    {
        LambdaQueryWrapper<CashFlowItem> wrapper = new LambdaQueryWrapper<CashFlowItem>()
                .like(StringUtils.isNotEmpty(query.getItemCode()), CashFlowItem::getItemCode, query.getItemCode())
                .like(StringUtils.isNotEmpty(query.getItemName()), CashFlowItem::getItemName, query.getItemName())
                .eq(StringUtils.isNotEmpty(query.getCashFlowCategory()), CashFlowItem::getCashFlowCategory,
                        query.getCashFlowCategory())
                .eq(StringUtils.isNotEmpty(query.getDirection()), CashFlowItem::getDirection, query.getDirection())
                .eq(query.getEnabled() != null, CashFlowItem::getEnabled, query.getEnabled())
                .orderByAsc(CashFlowItem::getItemCode);
        return cashFlowItemMapper.selectPage(page, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(CashFlowItem item)
    {
        validate(item, null);
        item.setId(null);
        item.setIsDeleted(0);
        AuditSupport.stampCreate(item);
        cashFlowItemMapper.insert(item);
        return item.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(CashFlowItem item)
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
        AuditSupport.stampUpdate(item);
        OptimisticLockUtils.checkUpdated(cashFlowItemMapper.updateById(item), "现金流量项目");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id)
    {
        CashFlowItem item = id == null ? null : cashFlowItemMapper.selectById(id);
        if (item == null)
        {
            return;
        }
        Long used = voucherLineMapper.selectCount(new LambdaQueryWrapper<GlVoucherLine>()
                .eq(GlVoucherLine::getCashFlowItemId, id));
        if (used != null && used > 0)
        {
            throw new ServiceException(String.format("现金流量项目【%s】已被凭证分录引用，不能删除，可改为停用",
                    item.getItemName()));
        }
        cashFlowItemMapper.deleteById(id);
    }

    private void validate(CashFlowItem item, Long excludeId)
    {
        if (StringUtils.isEmpty(item.getItemCode()))
        {
            throw new ServiceException("项目编码不能为空");
        }
        if (StringUtils.isEmpty(item.getItemName()))
        {
            throw new ServiceException("项目名称不能为空");
        }
        if (!FinanceConstants.CASH_FLOW_CATEGORIES.contains(item.getCashFlowCategory()))
        {
            throw new ServiceException("现金流量类别只能是 OPERATING / INVESTING / FINANCING");
        }
        if (!FinanceConstants.CASH_FLOW_DIRECTIONS.contains(item.getDirection()))
        {
            throw new ServiceException("现金流量方向只能是 INFLOW / OUTFLOW");
        }
        Long duplicated = cashFlowItemMapper.selectCount(new LambdaQueryWrapper<CashFlowItem>()
                .eq(CashFlowItem::getItemCode, item.getItemCode().trim())
                .ne(excludeId != null, CashFlowItem::getId, excludeId));
        if (duplicated != null && duplicated > 0)
        {
            throw new ServiceException(String.format("现金流量项目编码【%s】已存在", item.getItemCode()));
        }
        item.setItemCode(item.getItemCode().trim());
    }
}
