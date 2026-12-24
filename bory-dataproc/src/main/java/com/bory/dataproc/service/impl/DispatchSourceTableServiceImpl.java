package com.bory.dataproc.service.impl;

import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.dataproc.domain.DispatchSourceColumn;
import com.bory.dataproc.domain.DispatchSourceTable;
import com.bory.dataproc.mapper.DispatchSourceColumnMapper;
import com.bory.dataproc.mapper.DispatchSourceTableMapper;
import com.bory.dataproc.service.IDispatchSourceTableService;
import com.bory.system.helper.UserInfoHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 数据源表登记 Service实现
 *
 * @author bory
 */
@Service
public class DispatchSourceTableServiceImpl implements IDispatchSourceTableService
{
    @Autowired
    private DispatchSourceTableMapper sysSourceTableMapper;
    @Autowired
    private DispatchSourceColumnMapper sysSourceColumnMapper;
    @Autowired
    private UserInfoHelper userInfoHelper;

    @Override
    public DispatchSourceTable selectDispatchSourceTableById(Long id)
    {
        DispatchSourceTable table = sysSourceTableMapper.selectById(id);
        if (table != null)
        {
            // 加载关联的列映射信息
            table.setColumns(sysSourceColumnMapper.selectList(
                    new LambdaQueryWrapper<DispatchSourceColumn>()
                            .eq(DispatchSourceColumn::getTableId, id)
                            .orderByAsc(DispatchSourceColumn::getSortOrder)));
        }
        return table;
    }

    @Override
    public List<DispatchSourceTable> selectDispatchSourceTableList(DispatchSourceTable sysSourceTable)
    {
        List<DispatchSourceTable> list = sysSourceTableMapper.selectDispatchSourceTableJoinList(sysSourceTable);
        userInfoHelper.resolve(list);
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertDispatchSourceTable(DispatchSourceTable sysSourceTable)
    {
        // 检查唯一约束：同一数据源下表名不能重复
        checkUnique(sysSourceTable);
        int rows = sysSourceTableMapper.insert(sysSourceTable);
        // 如果包含列信息，级联保存列映射
        saveColumns(sysSourceTable);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateDispatchSourceTable(DispatchSourceTable sysSourceTable)
    {
        int rows = sysSourceTableMapper.updateById(sysSourceTable);
        // 如果包含列信息，先删除旧列再重新保存
        if (sysSourceTable.getColumns() != null)
        {
            sysSourceColumnMapper.delete(
                    new LambdaQueryWrapper<DispatchSourceColumn>()
                            .eq(DispatchSourceColumn::getTableId, sysSourceTable.getId()));
            saveColumns(sysSourceTable);
        }
        return rows;
    }

    /**
     * 检查唯一约束：同一数据源下表名不能重复
     */
    private void checkUnique(DispatchSourceTable sysSourceTable)
    {
        LambdaQueryWrapper<DispatchSourceTable> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DispatchSourceTable::getSourceId, sysSourceTable.getSourceId())
               .eq(DispatchSourceTable::getCode, sysSourceTable.getCode())
               .eq(DispatchSourceTable::getIsDeleted, "0");
        // 编辑时排除自身
        if (sysSourceTable.getId() != null)
        {
            wrapper.ne(DispatchSourceTable::getId, sysSourceTable.getId());
        }
        if (sysSourceTableMapper.selectCount(wrapper) > 0)
        {
            throw new ServiceException("该数据源下模块 '" + sysSourceTable.getCode() + "' 已存在");
        }
    }

    /**
     * 级联保存子表列映射信息
     */
    private void saveColumns(DispatchSourceTable sysSourceTable)
    {
        if (sysSourceTable.getColumns() != null && !sysSourceTable.getColumns().isEmpty())
        {
            int sortOrder = 0;
            for (DispatchSourceColumn column : sysSourceTable.getColumns())
            {
                column.setId(null);
                column.setTableId(sysSourceTable.getId());
                column.setSortOrder(sortOrder++);
                sysSourceColumnMapper.insert(column);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteDispatchSourceTableByIds(Long[] ids)
    {
        List<Long> idList = List.of(ids);
        // 级联删除关联的列映射
        sysSourceColumnMapper.delete(
                new LambdaQueryWrapper<DispatchSourceColumn>().in(DispatchSourceColumn::getTableId, idList));
        // 删除表记录
        return sysSourceTableMapper.deleteByIds(idList);
    }
}
