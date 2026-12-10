package com.bory.fms.service.impl;

import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.StringUtils;
import com.bory.fms.domain.FmAuxiliaryItem;
import com.bory.fms.domain.FmAuxiliaryType;
import com.bory.fms.domain.FmGlSubjectAuxRule;
import com.bory.fms.domain.FmGlVoucherLineAux;
import com.bory.fms.mapper.FmAuxiliaryItemMapper;
import com.bory.fms.mapper.FmAuxiliaryTypeMapper;
import com.bory.fms.mapper.FmGlSubjectAuxRuleMapper;
import com.bory.fms.mapper.FmGlVoucherLineAuxMapper;
import com.bory.fms.service.IFmAuxiliaryService;
import com.bory.fms.support.FmsAuditSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FmAuxiliaryServiceImpl implements IFmAuxiliaryService
{
    private final FmAuxiliaryTypeMapper typeMapper;
    private final FmAuxiliaryItemMapper itemMapper;
    private final FmGlSubjectAuxRuleMapper subjectAuxRuleMapper;
    private final FmGlVoucherLineAuxMapper voucherLineAuxMapper;

    public FmAuxiliaryServiceImpl(FmAuxiliaryTypeMapper typeMapper, FmAuxiliaryItemMapper itemMapper,
            FmGlSubjectAuxRuleMapper subjectAuxRuleMapper, FmGlVoucherLineAuxMapper voucherLineAuxMapper)
    {
        this.typeMapper = typeMapper;
        this.itemMapper = itemMapper;
        this.subjectAuxRuleMapper = subjectAuxRuleMapper;
        this.voucherLineAuxMapper = voucherLineAuxMapper;
    }

    @Override
    public List<FmAuxiliaryType> selectTypes()
    {
        return typeMapper.selectList(new LambdaQueryWrapper<FmAuxiliaryType>()
                .orderByAsc(FmAuxiliaryType::getTypeCode));
    }

    @Override
    public FmAuxiliaryType requireType(Long id)
    {
        FmAuxiliaryType type = id == null ? null : typeMapper.selectById(id);
        if (type == null)
        {
            throw new ServiceException("辅助核算类型不存在或已被删除");
        }
        return type;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createType(FmAuxiliaryType type)
    {
        validateType(type, null);
        type.setId(null);
        type.setIsDeleted(0);
        FmsAuditSupport.stampCreate(type);
        typeMapper.insert(type);
        return type.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateType(FmAuxiliaryType type)
    {
        if (type == null || type.getId() == null)
        {
            throw new ServiceException("辅助核算类型主键不能为空");
        }
        OptimisticLockUtils.requireVersion(type.getVersion(), "辅助核算类型");
        requireType(type.getId());
        validateType(type, type.getId());
        FmsAuditSupport.stampUpdate(type);
        OptimisticLockUtils.checkUpdated(typeMapper.updateById(type), "辅助核算类型");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteType(Long id)
    {
        FmAuxiliaryType type = requireType(id);
        Long items = itemMapper.selectCount(new LambdaQueryWrapper<FmAuxiliaryItem>()
                .eq(FmAuxiliaryItem::getTypeId, id));
        if (items != null && items > 0)
        {
            throw new ServiceException(String.format("辅助核算类型【%s】下仍有 %d 个档案，请先删除档案",
                    type.getTypeName(), items));
        }
        Long rules = subjectAuxRuleMapper.selectCount(new LambdaQueryWrapper<FmGlSubjectAuxRule>()
                .eq(FmGlSubjectAuxRule::getAuxiliaryTypeId, id));
        if (rules != null && rules > 0)
        {
            throw new ServiceException(String.format("辅助核算类型【%s】已被 %d 个科目的核算规则引用，不能删除",
                    type.getTypeName(), rules));
        }
        typeMapper.deleteById(id);
    }

    @Override
    public IPage<FmAuxiliaryItem> selectItemPage(Page<FmAuxiliaryItem> page, Long typeId, String keyword)
    {
        LambdaQueryWrapper<FmAuxiliaryItem> wrapper = new LambdaQueryWrapper<FmAuxiliaryItem>()
                .eq(typeId != null, FmAuxiliaryItem::getTypeId, typeId)
                .and(StringUtils.isNotEmpty(keyword), w -> w
                        .like(FmAuxiliaryItem::getItemCode, keyword)
                        .or()
                        .like(FmAuxiliaryItem::getItemName, keyword))
                .orderByAsc(FmAuxiliaryItem::getTypeId)
                .orderByAsc(FmAuxiliaryItem::getItemCode);
        return itemMapper.selectPage(page, wrapper);
    }

    @Override
    public List<FmAuxiliaryItem> selectItemsByType(Long typeId)
    {
        return itemMapper.selectList(new LambdaQueryWrapper<FmAuxiliaryItem>()
                .eq(FmAuxiliaryItem::getTypeId, typeId)
                .eq(FmAuxiliaryItem::getEnabled, 1)
                .orderByAsc(FmAuxiliaryItem::getItemCode));
    }

    @Override
    public FmAuxiliaryItem requireItem(Long id)
    {
        FmAuxiliaryItem item = id == null ? null : itemMapper.selectById(id);
        if (item == null)
        {
            throw new ServiceException("辅助核算档案不存在或已被删除");
        }
        return item;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createItem(FmAuxiliaryItem item)
    {
        validateItem(item, null);
        item.setId(null);
        item.setIsDeleted(0);
        FmsAuditSupport.stampCreate(item);
        itemMapper.insert(item);
        return item.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateItem(FmAuxiliaryItem item)
    {
        if (item == null || item.getId() == null)
        {
            throw new ServiceException("辅助核算档案主键不能为空");
        }
        OptimisticLockUtils.requireVersion(item.getVersion(), "辅助核算档案");
        requireItem(item.getId());
        validateItem(item, item.getId());
        FmsAuditSupport.stampUpdate(item);
        OptimisticLockUtils.checkUpdated(itemMapper.updateById(item), "辅助核算档案");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteItem(Long id)
    {
        FmAuxiliaryItem item = requireItem(id);
        Long used = voucherLineAuxMapper.selectCount(new LambdaQueryWrapper<FmGlVoucherLineAux>()
                .eq(FmGlVoucherLineAux::getAuxiliaryItemId, id));
        if (used != null && used > 0)
        {
            throw new ServiceException(String.format("辅助核算档案【%s】已被凭证分录引用，不能删除，可改为停用",
                    item.getItemName()));
        }
        itemMapper.deleteById(id);
    }

    private void validateType(FmAuxiliaryType type, Long excludeId)
    {
        if (StringUtils.isEmpty(type.getTypeCode()))
        {
            throw new ServiceException("类型编码不能为空");
        }
        if (StringUtils.isEmpty(type.getTypeName()))
        {
            throw new ServiceException("类型名称不能为空");
        }
        Long duplicated = typeMapper.selectCount(new LambdaQueryWrapper<FmAuxiliaryType>()
                .eq(FmAuxiliaryType::getTypeCode, type.getTypeCode().trim())
                .ne(excludeId != null, FmAuxiliaryType::getId, excludeId));
        if (duplicated != null && duplicated > 0)
        {
            throw new ServiceException(String.format("辅助核算类型编码【%s】已存在", type.getTypeCode()));
        }
        type.setTypeCode(type.getTypeCode().trim());
    }

    private void validateItem(FmAuxiliaryItem item, Long excludeId)
    {
        requireType(item.getTypeId());
        if (StringUtils.isEmpty(item.getItemCode()))
        {
            throw new ServiceException("档案编码不能为空");
        }
        if (StringUtils.isEmpty(item.getItemName()))
        {
            throw new ServiceException("档案名称不能为空");
        }
        Long duplicated = itemMapper.selectCount(new LambdaQueryWrapper<FmAuxiliaryItem>()
                .eq(FmAuxiliaryItem::getTypeId, item.getTypeId())
                .eq(FmAuxiliaryItem::getItemCode, item.getItemCode().trim())
                .ne(excludeId != null, FmAuxiliaryItem::getId, excludeId));
        if (duplicated != null && duplicated > 0)
        {
            throw new ServiceException(String.format("同一辅助核算类型下档案编码【%s】已存在", item.getItemCode()));
        }
        item.setItemCode(item.getItemCode().trim());
    }
}
