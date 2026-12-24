package com.bory.dataproc.service.impl;

import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.utils.StringUtils;
import com.bory.dataproc.domain.DispatchSourceColumn;
import com.bory.dataproc.mapper.DispatchSourceColumnMapper;
import com.bory.dataproc.service.IDispatchSourceColumnService;
import com.bory.system.helper.UserInfoHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 列转换信息 Service实现
 *
 * @author bory
 */
@Service
public class DispatchSourceColumnServiceImpl implements IDispatchSourceColumnService
{
    @Autowired
    private DispatchSourceColumnMapper sysSourceColumnMapper;
    @Autowired
    private UserInfoHelper userInfoHelper;

    @Override
    public DispatchSourceColumn selectDispatchSourceColumnById(Long id)
    {
        return sysSourceColumnMapper.selectById(id);
    }

    @Override
    public List<DispatchSourceColumn> selectDispatchSourceColumnByTableId(Long tableId)
    {
        return sysSourceColumnMapper.selectList(new LambdaQueryWrapper<DispatchSourceColumn>()
                .eq(DispatchSourceColumn::getTableId, tableId)
                .orderByAsc(DispatchSourceColumn::getSortOrder));
    }

    @Override
    public List<DispatchSourceColumn> selectDispatchSourceColumnList(DispatchSourceColumn sysSourceColumn)
    {
        String keyword = sysSourceColumn.getKeyword();
        LambdaQueryWrapper<DispatchSourceColumn> wrapper = new LambdaQueryWrapper<>();
        
        // tableId条件（有值时才加）
        if (sysSourceColumn.getTableId() != null) {
            wrapper.eq(DispatchSourceColumn::getTableId, sysSourceColumn.getTableId());
        }
        
        // 联合搜索：keyword同时搜索源列名和目标列名（OR条件）
        if (StringUtils.isNotEmpty(keyword)) {
            if (sysSourceColumn.getTableId() != null) {
                // tableId已作为第一个条件，可以安全使用AND
                wrapper.and(w -> w.like(DispatchSourceColumn::getCode, keyword)
                                  .or()
                                  .like(DispatchSourceColumn::getTargetColumn, keyword));
            } else {
                // tableId为空，keyword作为第一个条件
                wrapper.like(DispatchSourceColumn::getCode, keyword)
                       .or()
                       .like(DispatchSourceColumn::getTargetColumn, keyword);
            }
        } else {
            // 单独搜索（兼容旧参数）
            wrapper.like(sysSourceColumn.getCode() != null, DispatchSourceColumn::getCode, sysSourceColumn.getCode())
                   .like(sysSourceColumn.getTargetColumn() != null, DispatchSourceColumn::getTargetColumn, sysSourceColumn.getTargetColumn());
        }
        
        wrapper.eq(sysSourceColumn.getIsPk() != null, DispatchSourceColumn::getIsPk, sysSourceColumn.getIsPk())
               .eq(sysSourceColumn.getIsEnabled() != null, DispatchSourceColumn::getIsEnabled, sysSourceColumn.getIsEnabled())
               .orderByAsc(DispatchSourceColumn::getSortOrder);
        
        List<DispatchSourceColumn> list = sysSourceColumnMapper.selectList(wrapper);
        userInfoHelper.resolve(list);
        return list;
    }

    @Override
    public int insertDispatchSourceColumn(DispatchSourceColumn sysSourceColumn)
    {
        return sysSourceColumnMapper.insert(sysSourceColumn);
    }

    @Override
    public int updateDispatchSourceColumn(DispatchSourceColumn sysSourceColumn)
    {
        return sysSourceColumnMapper.updateById(sysSourceColumn);
    }

    @Override
    public int deleteDispatchSourceColumnByIds(Long[] ids)
    {
        return sysSourceColumnMapper.deleteByIds(List.of(ids));
    }
}
