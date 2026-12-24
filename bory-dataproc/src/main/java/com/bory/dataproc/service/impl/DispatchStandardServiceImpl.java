package com.bory.dataproc.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Collections;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bory.common.utils.StringUtils;
import com.bory.dataproc.domain.DispatchStandard;
import com.bory.dataproc.domain.DispatchSourceColumn;
import com.bory.dataproc.domain.DispatchSourceTable;
import com.bory.dataproc.mapper.DispatchStandardMapper;
import com.bory.dataproc.mapper.DispatchSourceTableMapper;
import com.bory.dataproc.service.IDispatchStandardService;
import com.bory.dataproc.service.IDispatchSourceColumnService;
import com.bory.dataproc.service.IDispatchSourceService;

/**
 * 数据标准-查询表 Service实现
 *
 * @author bory
 */
@Service
public class DispatchStandardServiceImpl implements IDispatchStandardService
{
    @Autowired
    private DispatchStandardMapper diDataStandardMapper;

    @Autowired
    private DispatchSourceTableMapper diSourceTableMapper;

    @Autowired
    private IDispatchSourceService diSourceService;

    @Autowired
    private IDispatchSourceColumnService diSourceColumnService;

    @Override
    public DispatchStandard selectDispatchStandardById(Long id)
    {
        return diDataStandardMapper.selectById(id);
    }

    @Override
    public List<DispatchStandard> selectDispatchStandardList(DispatchStandard diDataStandard)
    {
        return diDataStandardMapper.selectDispatchStandardJoinList(diDataStandard);
    }

    /**
     * 返回树结构：每个标准项下挂载其关联的 dat_source_table 列表（批量查询消除 N+1）
     */
    @Override
    public List<DispatchStandard> selectDispatchStandardTree(DispatchStandard diDataStandard)
    {
        List<DispatchStandard> stds = diDataStandardMapper.selectDispatchStandardJoinList(diDataStandard);
        if (stds.isEmpty())
        {
            return stds;
        }

        // 批量查询所有下属表（按 std_id IN ...）消除 N+1
        List<Long> stdIds = stds.stream().map(DispatchStandard::getId).collect(Collectors.toList());
        List<DispatchSourceTable> allTables = diSourceTableMapper.selectList(
                new LambdaQueryWrapper<DispatchSourceTable>()
                        .in(DispatchSourceTable::getStdId, stdIds)
                        .orderByAsc(DispatchSourceTable::getCode)
        );

        // 分组回填
        Map<Long, List<DispatchSourceTable>> tableMap = allTables.stream()
                .collect(Collectors.groupingBy(DispatchSourceTable::getStdId));
        for (DispatchStandard std : stds)
        {
            std.setTables(tableMap.getOrDefault(std.getId(), Collections.emptyList()));
        }
        return stds;
    }

    @Override
    public int insertDispatchStandard(DispatchStandard diDataStandard)
    {
        return diDataStandardMapper.insert(diDataStandard);
    }

    @Override
    public int updateDispatchStandard(DispatchStandard diDataStandard)
    {
        return diDataStandardMapper.updateById(diDataStandard);
    }

    @Override
    @Transactional
    public int deleteDispatchStandardByIds(Long[] ids)
    {
        // 级联清除下属表的 std_id（不删表本身，仅解除关联）
        diSourceTableMapper.update(null,
                new LambdaUpdateWrapper<DispatchSourceTable>()
                        .in(DispatchSourceTable::getStdId, List.of(ids))
                        .set(DispatchSourceTable::getStdId, null)
        );
        return diDataStandardMapper.deleteBatchIds(List.of(ids));
    }

    /**
     * 同步字段：先删除该表已有字段，再从远程数据源采集写回 dat_source_column。
     */
    @Override
    @Transactional
    public int syncColumns(Long tableId)
    {
        DispatchSourceTable table = diSourceTableMapper.selectById(tableId);
        if (table == null || table.getSourceId() == null || StringUtils.isEmpty(table.getCode()))
        {
            return 0;
        }

        // 1. 清空旧字段
        List<DispatchSourceColumn> oldCols = diSourceColumnService.selectDispatchSourceColumnByTableId(tableId);
        if (!oldCols.isEmpty())
        {
            Long[] oldIds = oldCols.stream().map(DispatchSourceColumn::getId).toArray(Long[]::new);
            diSourceColumnService.deleteDispatchSourceColumnByIds(oldIds);
        }

        // 2. 从远程采集并写回(按登记时记录的数据库名取列)
        List<Map<String, Object>> remoteCols = diSourceService.selectRemoteTableColumns(table.getSourceId(), table.getSourceDatabase(), table.getCode());
        int order = 0;
        for (Map<String, Object> col : remoteCols)
        {
            DispatchSourceColumn c = new DispatchSourceColumn();
            c.setTableId(tableId);
            c.setCode(str(col.get("columnName")));
            c.setName(str(col.get("columnName")));
            c.setSourceType(str(col.get("typeName")));
            c.setColumnComment(str(col.get("remarks")));
            if (col.get("columnSize") != null)
            {
                c.setDataLength(Integer.valueOf(col.get("columnSize").toString()));
            }
            c.setIsPk(Boolean.TRUE.equals(col.get("isPk")) ? 1 : 0);
            c.setIsEnabled(1);
            c.setSortOrder(order++);
            diSourceColumnService.insertDispatchSourceColumn(c);
        }
        return remoteCols.size();
    }

    private String str(Object o)
    {
        return o == null ? null : o.toString();
    }
}
