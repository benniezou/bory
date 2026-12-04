package com.bory.dataproc.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.dataproc.domain.DispatchFunction;
import com.bory.dataproc.mapper.DispatchFunctionMapper;
import com.bory.dataproc.service.IDispatchFunctionService;
import com.bory.dataproc.service.IDispatchSqlExecutorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 数据调度-字段处理函数库 Service实现
 *
 * @author bory
 */
@Service
public class DispatchFunctionServiceImpl implements IDispatchFunctionService
{
    @Autowired
    private DispatchFunctionMapper diFieldFunctionMapper;

    @Autowired
    private IDispatchSqlExecutorService sqlExecutorService;

    @Override
    public DispatchFunction selectDispatchFunctionById(Long id)
    {
        return diFieldFunctionMapper.selectById(id);
    }

    @Override
    public List<DispatchFunction> selectDispatchFunctionList(DispatchFunction query)
    {
        LambdaQueryWrapper<DispatchFunction> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            wrapper.like(StringUtils.isNotEmpty(query.getName()), DispatchFunction::getName, query.getName());
            wrapper.like(StringUtils.isNotEmpty(query.getCode()), DispatchFunction::getCode, query.getCode());
            wrapper.eq(StringUtils.isNotEmpty(query.getFuncType()), DispatchFunction::getFuncType, query.getFuncType());
            wrapper.eq(StringUtils.isNotEmpty(query.getCategory()), DispatchFunction::getCategory, query.getCategory());
            wrapper.eq(StringUtils.isNotEmpty(query.getIsEnabled()), DispatchFunction::getIsEnabled, query.getIsEnabled());
        }
        wrapper.orderByAsc(DispatchFunction::getOrderNum).orderByAsc(DispatchFunction::getId);
        return diFieldFunctionMapper.selectList(wrapper);
    }

    @Override
    public List<DispatchFunction> selectEnabledFunctionList()
    {
        LambdaQueryWrapper<DispatchFunction> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DispatchFunction::getIsEnabled, "1");
        wrapper.orderByAsc(DispatchFunction::getOrderNum).orderByAsc(DispatchFunction::getId);
        return diFieldFunctionMapper.selectList(wrapper);
    }

    @Override
    public int insertDispatchFunction(DispatchFunction function)
    {
        checkFuncCodeUnique(function);
        validateLookupExpression(function);
        if (StringUtils.isEmpty(function.getFuncType()))
        {
            function.setFuncType("BUILTIN");
        }
        if (StringUtils.isEmpty(function.getIsEnabled()))
        {
            function.setIsEnabled("1");
        }
        if (function.getOrderNum() == null)
        {
            function.setOrderNum(0);
        }
        return diFieldFunctionMapper.insert(function);
    }

    @Override
    public int updateDispatchFunction(DispatchFunction function)
    {
        checkFuncCodeUnique(function);
        validateLookupExpression(function);
        return diFieldFunctionMapper.updateById(function);
    }

    @Override
    public int deleteDispatchFunctionByIds(Long[] ids)
    {
        return diFieldFunctionMapper.deleteBatchIds(java.util.Arrays.asList(ids));
    }

    /** func_code 全局唯一校验 */
    private void checkFuncCodeUnique(DispatchFunction function)
    {
        if (StringUtils.isEmpty(function.getCode()))
        {
            throw new ServiceException("函数编码不能为空");
        }
        LambdaQueryWrapper<DispatchFunction> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DispatchFunction::getCode, function.getCode());
        wrapper.ne(function.getId() != null, DispatchFunction::getId, function.getId());
        Long count = diFieldFunctionMapper.selectCount(wrapper);
        if (count != null && count > 0)
        {
            throw new ServiceException("函数编码已存在: " + function.getCode());
        }
    }

    /**
     * LOOKUP 类型的函数在保存当场验表达式，不留到运行期。
     *
     * <p>校验口径与引擎执行时用的是同一套：形状走 TargetLookupResolver.parse、只读走引擎现成的
     * validateLookupSql(护栏即单语句、仅 SELECT 那条)。这里另写一套解析的话，
     * 就会出现「这里存得下、同步时才红」的配置，而运行期那一下是整批失败。</p>
     */
    private void validateLookupExpression(DispatchFunction function)
    {
        if (!"LOOKUP".equalsIgnoreCase(function.getFuncType()))
        {
            return;
        }
        if (StringUtils.isEmpty(function.getExpression()))
        {
            throw new ServiceException("LOOKUP(目标库反查)必须填反查 SQL，形如 "
                    + "SELECT id FROM material_material WHERE code = {part}");
        }
        String bad = sqlExecutorService.validateLookupSql(function.getExpression());
        if (bad != null)
        {
            throw new ServiceException("LOOKUP 表达式不可用: " + bad);
        }
    }
}
