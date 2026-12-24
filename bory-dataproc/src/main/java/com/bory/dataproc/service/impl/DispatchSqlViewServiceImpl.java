package com.bory.dataproc.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.dataproc.domain.DispatchSqlView;
import com.bory.dataproc.domain.dto.SqlExecuteRequest;
import com.bory.dataproc.domain.dto.SqlExecuteResult;
import com.bory.dataproc.mapper.DispatchSqlViewMapper;
import com.bory.dataproc.service.IDispatchSqlExecutorService;
import com.bory.dataproc.service.IDispatchSqlViewService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * SQL视图Service业务层处理
 *
 * @author bory
 */
@Service
public class DispatchSqlViewServiceImpl implements IDispatchSqlViewService
{
    @Autowired
    private DispatchSqlViewMapper sysSqlViewMapper;

    @Autowired
    private IDispatchSqlExecutorService sqlExecutorService;

    @Override
    public DispatchSqlView selectDispatchSqlViewById(Long id)
    {
        return sysSqlViewMapper.selectById(id);
    }

    @Override
    public List<DispatchSqlView> selectDispatchSqlViewList(DispatchSqlView sysSqlView)
    {
        return sysSqlViewMapper.selectList(buildQueryWrapper(sysSqlView));
    }

    @Override
    public int insertDispatchSqlView(DispatchSqlView sysSqlView)
    {
        preflight(sysSqlView, null);
        // is_public / sort_order 在 dat_sql_view 上是 NOT NULL 且库上没有默认值：
        // 这两个开关不在新建表单里，漏传就直接 ERROR 1364，所以只在写入路径补默认，
        // 不放实体初始值——本服务的 update 允许只带改动字段，实体缺省会覆盖掉库里的现值。
        if (sysSqlView.getIsPublic() == null)
        {
            sysSqlView.setIsPublic(0);
        }
        if (sysSqlView.getSortOrder() == null)
        {
            sysSqlView.setSortOrder(0);
        }
        return sysSqlViewMapper.insert(sysSqlView);
    }

    @Override
    public int updateDispatchSqlView(DispatchSqlView sysSqlView)
    {
        preflight(sysSqlView, selectDispatchSqlViewById(sysSqlView.getId()));
        return sysSqlViewMapper.updateById(sysSqlView);
    }

    /**
     * 保存期源端预检。只在 SQL 正文、数据源或库名之一真的出现在这次提交里时才探——
     * 「只改个视图名」不该被一条此刻编译不过的旧正文挡住，而那份正文只要没人碰就还是原来那条。
     * 请求可能只带改动字段，所以按「提交值优先、没提交就用库里那份」合并后再检。
     */
    private void preflight(DispatchSqlView view, DispatchSqlView db)
    {
        boolean touched = StringUtils.isNotEmpty(view.getSqlContent())
                || StringUtils.isNotEmpty(view.getSourceName())
                || StringUtils.isNotEmpty(view.getDatabaseName());
        if (!touched)
        {
            return;
        }
        String sql = pick(view.getSqlContent(), db == null ? null : db.getSqlContent());
        String sourceName = pick(view.getSourceName(), db == null ? null : db.getSourceName());
        String databaseName = pick(view.getDatabaseName(), db == null ? null : db.getDatabaseName());
        String error = sqlExecutorService.preflightViewSql(sourceName, databaseName, sql);
        if (error != null)
        {
            throw new ServiceException("SQL 视图未通过源端校验: " + error);
        }
    }

    private String pick(String submitted, String stored)
    {
        return StringUtils.isNotEmpty(submitted) ? submitted : stored;
    }

    @Override
    public int deleteDispatchSqlViewByIds(Long[] ids)
    {
        return sysSqlViewMapper.deleteBatchIds(java.util.Arrays.asList(ids));
    }

    @Override
    public int deleteDispatchSqlViewById(Long id)
    {
        return sysSqlViewMapper.deleteById(id);
    }

    @Override
    public SqlExecuteResult testSqlView(Long id, Map<String, Object> params)
    {
        DispatchSqlView sqlView = selectDispatchSqlViewById(id);
        if (sqlView == null)
        {
            throw new ServiceException("SQL视图不存在");
        }

        SqlExecuteRequest request = new SqlExecuteRequest();
        request.setSourceName(sqlView.getSourceName());
        request.setDatabaseName(sqlView.getDatabaseName());
        request.setSql(sqlView.getSqlContent());
        request.setParams(params);
        request.setPageNum(1);
        request.setPageSize(100);
        // 视图测试为只读预览，强制只读，拒绝写操作与DDL
        request.setReadOnly(true);

        return sqlExecutorService.executeSql(request);
    }

    /**
     * 构建查询条件
     */
    private LambdaQueryWrapper<DispatchSqlView> buildQueryWrapper(DispatchSqlView sysSqlView)
    {
        LambdaQueryWrapper<DispatchSqlView> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.isNotEmpty(sysSqlView.getName()), DispatchSqlView::getName, sysSqlView.getName());
        wrapper.eq(sysSqlView.getGroupId() != null, DispatchSqlView::getGroupId, sysSqlView.getGroupId());
        wrapper.eq(StringUtils.isNotEmpty(sysSqlView.getSourceName()), DispatchSqlView::getSourceName, sysSqlView.getSourceName());
        wrapper.orderByAsc(DispatchSqlView::getSortOrder).orderByAsc(DispatchSqlView::getId);
        return wrapper;
    }
}
