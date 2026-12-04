package com.bory.dataproc.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.bory.dataproc.mapper.AuthParamMapper;
import com.bory.dataproc.domain.AuthParam;
import com.bory.dataproc.service.IAuthParamService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

/**
 * 接口参数Service业务层处理
 * <p>
 * 实现接口参数的基本 CRUD 操作。
 * 参数的增删通常由接口定义的新增/更新/删除操作级联触发，
 * 也可通过本 Service 独立操作。
 * </p>
 * 
 * @author bory
 * @date 2026-09-18
 */
@Service
public class AuthParamServiceImpl implements IAuthParamService 
{
    /** 接口参数Mapper */
    @Autowired
    private AuthParamMapper apiParamMapper;

    /**
     * 根据ID查询接口参数
     * 
     * @param id 接口参数主键ID
     * @return 接口参数
     */
    @Override
    public AuthParam selectApiParamById(Long id)
    {
        return apiParamMapper.selectById(id);
    }

    /**
     * 查询接口参数列表，支持按接口定义ID筛选
     * 
     * @param apiParam 查询条件
     * @return 接口参数集合
     */
    @Override
    public List<AuthParam> selectApiParamList(AuthParam apiParam)
    {
        return apiParamMapper.selectList(paramWrapper(apiParam));
    }

    /**
     * 分页查询接口参数，条件与 {@link #selectApiParamList(AuthParam)} 同源
     *
     * @param page     分页参数
     * @param apiParam 查询条件
     * @return 分页结果
     */
    @Override
    public IPage<AuthParam> selectApiParamPage(Page<AuthParam> page, AuthParam apiParam)
    {
        return apiParamMapper.selectPage(page, paramWrapper(apiParam));
    }

    /** 条件构造只此一份：分页与不分页必须用同一套条件 */
    private LambdaQueryWrapper<AuthParam> paramWrapper(AuthParam apiParam)
    {
        return new LambdaQueryWrapper<AuthParam>(apiParam)
                .eq(apiParam.getApiId() != null, AuthParam::getApiId, apiParam.getApiId());
    }

    /**
     * 新增接口参数
     * 
     * @param apiParam 接口参数
     * @return 受影响的行数
     */
    @Override
    public int insertApiParam(AuthParam apiParam)
    {
        return apiParamMapper.insert(apiParam);
    }

    /**
     * 修改接口参数
     * 
     * @param apiParam 接口参数
     * @return 受影响的行数
     */
    @Override
    public int updateApiParam(AuthParam apiParam)
    {
        apiParamMapper.physicalDeleteById(apiParam.getId());
        apiParam.setId(null);
        return apiParamMapper.insert(apiParam);
    }

    /**
     * 批量删除接口参数
     * 
     * @param ids 需要删除的接口参数主键ID数组
     * @return 受影响的行数
     */
    @Override
    public int deleteApiParamByIds(Long[] ids)
    {
        return apiParamMapper.deleteByIds(List.of(ids));
    }

    /**
     * 删除单个接口参数
     * 
     * @param id 接口参数主键ID
     * @return 受影响的行数
     */
    @Override
    public int deleteApiParamById(Long id)
    {
        return apiParamMapper.deleteById(id);
    }
}
