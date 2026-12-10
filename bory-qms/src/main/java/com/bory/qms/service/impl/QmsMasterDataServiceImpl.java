package com.bory.qms.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmDefectCode;
import com.bory.qms.domain.QmInspectionDefect;
import com.bory.qms.domain.QmInspectionItem;
import com.bory.qms.domain.QmInspectionPlanItem;
import com.bory.qms.domain.QmInspectionTaskItem;
import com.bory.qms.mapper.QmDefectCodeMapper;
import com.bory.qms.mapper.QmInspectionDefectMapper;
import com.bory.qms.mapper.QmInspectionItemMapper;
import com.bory.qms.mapper.QmInspectionPlanItemMapper;
import com.bory.qms.mapper.QmInspectionTaskItemMapper;
import com.bory.qms.service.IQmsMasterDataService;
import com.bory.system.service.IBusinessCodeService;

/**
 * 质量基础数据服务实现
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class QmsMasterDataServiceImpl implements IQmsMasterDataService
{
    @Autowired
    private QmInspectionItemMapper itemMapper;

    @Autowired
    private QmDefectCodeMapper defectCodeMapper;

    @Autowired
    private QmInspectionPlanItemMapper planItemMapper;

    @Autowired
    private QmInspectionTaskItemMapper taskItemMapper;

    @Autowired
    private QmInspectionDefectMapper inspectionDefectMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<QmInspectionItem> selectItemPage(Page<QmInspectionItem> page, QmInspectionItem query)
    {
        QmInspectionItem q = query == null ? new QmInspectionItem() : query;
        return itemMapper.selectPage(page, new LambdaQueryWrapper<QmInspectionItem>()
                .like(StringUtils.hasText(q.getItemCode()), QmInspectionItem::getItemCode, q.getItemCode())
                .like(StringUtils.hasText(q.getItemName()), QmInspectionItem::getItemName, q.getItemName())
                .eq(StringUtils.hasText(q.getItemCategory()), QmInspectionItem::getItemCategory, q.getItemCategory())
                .eq(StringUtils.hasText(q.getDataType()), QmInspectionItem::getDataType, q.getDataType())
                .eq(q.getEnabled() != null, QmInspectionItem::getEnabled, q.getEnabled())
                .orderByAsc(QmInspectionItem::getSortNo)
                .orderByDesc(QmInspectionItem::getId));
    }

    @Override
    public List<QmInspectionItem> selectItemList()
    {
        return itemMapper.selectList(new LambdaQueryWrapper<QmInspectionItem>()
                .eq(QmInspectionItem::getEnabled, 1)
                .orderByAsc(QmInspectionItem::getSortNo)
                .orderByAsc(QmInspectionItem::getItemCode));
    }

    @Override
    public QmInspectionItem selectItem(Long id)
    {
        QmInspectionItem item = itemMapper.selectById(id);
        if (item == null)
        {
            throw new ServiceException("检验项目不存在：" + id);
        }
        return item;
    }

    @Override
    public void createItem(QmInspectionItem item, Long userId)
    {
        if (item != null && !StringUtils.hasText(item.getItemCode()))
        {
            item.setItemCode(businessCodeService.generate(QmsStatus.CodeRule.ITEM));
        }
        validateItem(item);
        Long exists = itemMapper.selectCount(new LambdaQueryWrapper<QmInspectionItem>()
                .eq(QmInspectionItem::getItemCode, item.getItemCode()));
        if (exists != null && exists > 0)
        {
            throw new ServiceException("检验项目编码已存在：" + item.getItemCode());
        }
        item.setId(null);
        item.setCreatedBy(userId);
        item.setUpdatedBy(userId);
        if (item.getEnabled() == null)
        {
            item.setEnabled(1);
        }
        if (item.getSortNo() == null)
        {
            item.setSortNo(0);
        }
        itemMapper.insert(item);
    }

    @Override
    public void updateItem(QmInspectionItem item, Long userId)
    {
        if (item.getId() == null)
        {
            throw new ServiceException("缺少检验项目ID");
        }
        validateItem(item);
        Long exists = itemMapper.selectCount(new LambdaQueryWrapper<QmInspectionItem>()
                .eq(QmInspectionItem::getItemCode, item.getItemCode())
                .ne(QmInspectionItem::getId, item.getId()));
        if (exists != null && exists > 0)
        {
            throw new ServiceException("检验项目编码已存在：" + item.getItemCode());
        }
        item.setUpdatedBy(userId);
        itemMapper.updateById(item);
    }

    @Override
    public void deleteItem(Long id)
    {
        Long planRefs = planItemMapper.selectCount(new LambdaQueryWrapper<QmInspectionPlanItem>()
                .eq(QmInspectionPlanItem::getInspectionItemId, id));
        Long taskRefs = taskItemMapper.selectCount(new LambdaQueryWrapper<QmInspectionTaskItem>()
                .eq(QmInspectionTaskItem::getInspectionItemId, id));
        if ((planRefs != null && planRefs > 0) || (taskRefs != null && taskRefs > 0))
        {
            throw new ServiceException("检验项目已被检验方案或任务引用，不能删除；请改为停用");
        }
        itemMapper.deleteById(id);
    }

    @Override
    public IPage<QmDefectCode> selectDefectPage(Page<QmDefectCode> page, QmDefectCode query)
    {
        QmDefectCode q = query == null ? new QmDefectCode() : query;
        return defectCodeMapper.selectPage(page, new LambdaQueryWrapper<QmDefectCode>()
                .like(StringUtils.hasText(q.getDefectCode()), QmDefectCode::getDefectCode, q.getDefectCode())
                .like(StringUtils.hasText(q.getDefectName()), QmDefectCode::getDefectName, q.getDefectName())
                .eq(StringUtils.hasText(q.getDefectCategory()), QmDefectCode::getDefectCategory, q.getDefectCategory())
                .eq(StringUtils.hasText(q.getDefectLevel()), QmDefectCode::getDefectLevel, q.getDefectLevel())
                .eq(q.getEnabled() != null, QmDefectCode::getEnabled, q.getEnabled())
                .orderByAsc(QmDefectCode::getDefectCode)
                .orderByDesc(QmDefectCode::getId));
    }

    @Override
    public List<QmDefectCode> selectDefectList()
    {
        return defectCodeMapper.selectList(new LambdaQueryWrapper<QmDefectCode>()
                .eq(QmDefectCode::getEnabled, 1)
                .orderByAsc(QmDefectCode::getDefectCode));
    }

    @Override
    public QmDefectCode selectDefect(Long id)
    {
        QmDefectCode defect = defectCodeMapper.selectById(id);
        if (defect == null)
        {
            throw new ServiceException("缺陷代码不存在：" + id);
        }
        return defect;
    }

    @Override
    public void createDefect(QmDefectCode defect, Long userId)
    {
        validateDefect(defect);
        Long exists = defectCodeMapper.selectCount(new LambdaQueryWrapper<QmDefectCode>()
                .eq(QmDefectCode::getDefectCode, defect.getDefectCode()));
        if (exists != null && exists > 0)
        {
            throw new ServiceException("缺陷代码已存在：" + defect.getDefectCode());
        }
        defect.setId(null);
        defect.setCreatedBy(userId);
        defect.setUpdatedBy(userId);
        if (defect.getEnabled() == null)
        {
            defect.setEnabled(1);
        }
        defectCodeMapper.insert(defect);
    }

    @Override
    public void updateDefect(QmDefectCode defect, Long userId)
    {
        if (defect.getId() == null)
        {
            throw new ServiceException("缺少缺陷代码ID");
        }
        validateDefect(defect);
        Long exists = defectCodeMapper.selectCount(new LambdaQueryWrapper<QmDefectCode>()
                .eq(QmDefectCode::getDefectCode, defect.getDefectCode())
                .ne(QmDefectCode::getId, defect.getId()));
        if (exists != null && exists > 0)
        {
            throw new ServiceException("缺陷代码已存在：" + defect.getDefectCode());
        }
        defect.setUpdatedBy(userId);
        defectCodeMapper.updateById(defect);
    }

    @Override
    public void deleteDefect(Long id)
    {
        Long refs = inspectionDefectMapper.selectCount(new LambdaQueryWrapper<QmInspectionDefect>()
                .eq(QmInspectionDefect::getDefectCodeId, id));
        if (refs != null && refs > 0)
        {
            throw new ServiceException("缺陷代码已被检验缺陷记录引用，不能删除；请改为停用");
        }
        defectCodeMapper.deleteById(id);
    }

    private void validateItem(QmInspectionItem item)
    {
        if (item == null || !StringUtils.hasText(item.getItemCode()) || !StringUtils.hasText(item.getItemName()))
        {
            throw new ServiceException("检验项目编码与名称必填");
        }
        if (!StringUtils.hasText(item.getDataType()))
        {
            throw new ServiceException("检验项目数据类型必填");
        }
    }

    private void validateDefect(QmDefectCode defect)
    {
        if (defect == null || !StringUtils.hasText(defect.getDefectCode()) || !StringUtils.hasText(defect.getDefectName()))
        {
            throw new ServiceException("缺陷代码与名称必填");
        }
    }
}
