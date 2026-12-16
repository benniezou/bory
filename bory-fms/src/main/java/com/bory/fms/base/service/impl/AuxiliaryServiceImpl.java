package com.bory.fms.base.service.impl;

import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.StringUtils;
import com.bory.fms.base.domain.AuxiliaryItem;
import com.bory.fms.base.domain.AuxiliaryType;
import com.bory.fms.gl.domain.GlSubjectAuxRule;
import com.bory.fms.gl.domain.GlVoucherLineAux;
import com.bory.fms.base.mapper.AuxiliaryItemMapper;
import com.bory.fms.base.mapper.AuxiliaryTypeMapper;
import com.bory.fms.gl.mapper.GlSubjectAuxRuleMapper;
import com.bory.fms.gl.mapper.GlVoucherLineAuxMapper;
import com.bory.fms.base.service.IAuxiliaryService;
import com.bory.fms.support.AuditSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuxiliaryServiceImpl implements IAuxiliaryService
{
    private final AuxiliaryTypeMapper typeMapper;
    private final AuxiliaryItemMapper itemMapper;
    private final GlSubjectAuxRuleMapper subjectAuxRuleMapper;
    private final GlVoucherLineAuxMapper voucherLineAuxMapper;

    public AuxiliaryServiceImpl(AuxiliaryTypeMapper typeMapper, AuxiliaryItemMapper itemMapper,
            GlSubjectAuxRuleMapper subjectAuxRuleMapper, GlVoucherLineAuxMapper voucherLineAuxMapper)
    {
        this.typeMapper = typeMapper;
        this.itemMapper = itemMapper;
        this.subjectAuxRuleMapper = subjectAuxRuleMapper;
        this.voucherLineAuxMapper = voucherLineAuxMapper;
    }

    @Override
    public List<AuxiliaryType> selectTypes()
    {
        return typeMapper.selectList(new LambdaQueryWrapper<AuxiliaryType>()
                .orderByAsc(AuxiliaryType::getTypeCode));
    }

    @Override
    public AuxiliaryType requireType(Long id)
    {
        AuxiliaryType type = id == null ? null : typeMapper.selectById(id);
        if (type == null)
        {
            throw new ServiceException("辅助核算类型不存在或已被删除");
        }
        return type;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createType(AuxiliaryType type)
    {
        validateType(type, null);
        type.setId(null);
        type.setIsDeleted(0);
        AuditSupport.stampCreate(type);
        typeMapper.insert(type);
        return type.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateType(AuxiliaryType type)
    {
        if (type == null || type.getId() == null)
        {
            throw new ServiceException("辅助核算类型主键不能为空");
        }
        OptimisticLockUtils.requireVersion(type.getVersion(), "辅助核算类型");
        requireType(type.getId());
        validateType(type, type.getId());
        AuditSupport.stampUpdate(type);
        OptimisticLockUtils.checkUpdated(typeMapper.updateById(type), "辅助核算类型");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteType(Long id)
    {
        AuxiliaryType type = requireType(id);
        Long items = itemMapper.selectCount(new LambdaQueryWrapper<AuxiliaryItem>()
                .eq(AuxiliaryItem::getTypeId, id));
        if (items != null && items > 0)
        {
            throw new ServiceException(String.format("辅助核算类型【%s】下仍有 %d 个档案，请先删除档案",
                    type.getTypeName(), items));
        }
        Long rules = subjectAuxRuleMapper.selectCount(new LambdaQueryWrapper<GlSubjectAuxRule>()
                .eq(GlSubjectAuxRule::getAuxiliaryTypeId, id));
        if (rules != null && rules > 0)
        {
            throw new ServiceException(String.format("辅助核算类型【%s】已被 %d 个科目的核算规则引用，不能删除",
                    type.getTypeName(), rules));
        }
        typeMapper.deleteById(id);
    }

    @Override
    public IPage<AuxiliaryItem> selectItemPage(Page<AuxiliaryItem> page, Long typeId, String keyword)
    {
        LambdaQueryWrapper<AuxiliaryItem> wrapper = new LambdaQueryWrapper<AuxiliaryItem>()
                .eq(typeId != null, AuxiliaryItem::getTypeId, typeId)
                .and(StringUtils.isNotEmpty(keyword), w -> w
                        .like(AuxiliaryItem::getItemCode, keyword)
                        .or()
                        .like(AuxiliaryItem::getItemName, keyword))
                .orderByAsc(AuxiliaryItem::getTypeId)
                .orderByAsc(AuxiliaryItem::getItemCode);
        return itemMapper.selectPage(page, wrapper);
    }

    @Override
    public List<AuxiliaryItem> selectItemsByType(Long typeId)
    {
        return itemMapper.selectList(new LambdaQueryWrapper<AuxiliaryItem>()
                .eq(AuxiliaryItem::getTypeId, typeId)
                .eq(AuxiliaryItem::getEnabled, 1)
                .orderByAsc(AuxiliaryItem::getItemCode));
    }

    @Override
    public AuxiliaryItem requireItem(Long id)
    {
        AuxiliaryItem item = id == null ? null : itemMapper.selectById(id);
        if (item == null)
        {
            throw new ServiceException("辅助核算档案不存在或已被删除");
        }
        return item;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createItem(AuxiliaryItem item)
    {
        validateItem(item, null);
        item.setId(null);
        item.setIsDeleted(0);
        AuditSupport.stampCreate(item);
        itemMapper.insert(item);
        return item.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateItem(AuxiliaryItem item)
    {
        if (item == null || item.getId() == null)
        {
            throw new ServiceException("辅助核算档案主键不能为空");
        }
        OptimisticLockUtils.requireVersion(item.getVersion(), "辅助核算档案");
        requireItem(item.getId());
        validateItem(item, item.getId());
        AuditSupport.stampUpdate(item);
        OptimisticLockUtils.checkUpdated(itemMapper.updateById(item), "辅助核算档案");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteItem(Long id)
    {
        AuxiliaryItem item = requireItem(id);
        Long used = voucherLineAuxMapper.selectCount(new LambdaQueryWrapper<GlVoucherLineAux>()
                .eq(GlVoucherLineAux::getAuxiliaryItemId, id));
        if (used != null && used > 0)
        {
            throw new ServiceException(String.format("辅助核算档案【%s】已被凭证分录引用，不能删除，可改为停用",
                    item.getItemName()));
        }
        itemMapper.deleteById(id);
    }

    private void validateType(AuxiliaryType type, Long excludeId)
    {
        if (StringUtils.isEmpty(type.getTypeCode()))
        {
            throw new ServiceException("类型编码不能为空");
        }
        if (StringUtils.isEmpty(type.getTypeName()))
        {
            throw new ServiceException("类型名称不能为空");
        }
        Long duplicated = typeMapper.selectCount(new LambdaQueryWrapper<AuxiliaryType>()
                .eq(AuxiliaryType::getTypeCode, type.getTypeCode().trim())
                .ne(excludeId != null, AuxiliaryType::getId, excludeId));
        if (duplicated != null && duplicated > 0)
        {
            throw new ServiceException(String.format("辅助核算类型编码【%s】已存在", type.getTypeCode()));
        }
        type.setTypeCode(type.getTypeCode().trim());
    }

    private void validateItem(AuxiliaryItem item, Long excludeId)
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
        Long duplicated = itemMapper.selectCount(new LambdaQueryWrapper<AuxiliaryItem>()
                .eq(AuxiliaryItem::getTypeId, item.getTypeId())
                .eq(AuxiliaryItem::getItemCode, item.getItemCode().trim())
                .ne(excludeId != null, AuxiliaryItem::getId, excludeId));
        if (duplicated != null && duplicated > 0)
        {
            throw new ServiceException(String.format("同一辅助核算类型下档案编码【%s】已存在", item.getItemCode()));
        }
        item.setItemCode(item.getItemCode().trim());
    }
}
