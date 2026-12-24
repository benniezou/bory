package com.bory.dataproc.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.bory.dataproc.mapper.AuthCorpMapper;
import com.bory.dataproc.domain.AuthCorp;
import com.bory.dataproc.service.IAuthCorpService;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

/**
 * 公司信息Service业务层处理
 * <p>
 * 实现公司信息的 CRUD 操作，包括：
 * - 按公司名称模糊查询
 * - 提供选择器查询接口（仅返回 id 和 corpName）
 * </p>
 * 
 * @author bory
 * @date 2026-09-18
 */
@Service
public class AuthCorpServiceImpl implements IAuthCorpService 
{
    /** 公司信息Mapper */
    @Autowired
    private AuthCorpMapper apiCorpMapper;

    /**
     * 根据ID查询公司信息
     *
     * @param id 公司主键ID
     * @return 公司信息
     */
    @Override
    public AuthCorp selectApiCorpById(Long id)
    {
        return apiCorpMapper.selectById(id);
    }

    /**
     * 查询公司信息列表，支持按公司名称模糊查询
     *
     * @param corp 查询条件
     * @return 公司信息集合
     */
    @Override
    public List<AuthCorp> selectApiCorpList(AuthCorp corp)
    {
        return apiCorpMapper.selectList(corpWrapper(corp));
    }

    /**
     * 分页查询公司信息，条件与 {@link #selectApiCorpList(AuthCorp)} 同源
     *
     * @param page 分页参数
     * @param corp 查询条件
     * @return 分页结果
     */
    @Override
    public IPage<AuthCorp> selectApiCorpPage(Page<AuthCorp> page, AuthCorp corp)
    {
        return apiCorpMapper.selectPage(page, corpWrapper(corp));
    }

    /** 条件构造只此一份：分页与不分页必须用同一套条件 */
    private LambdaQueryWrapper<AuthCorp> corpWrapper(AuthCorp corp)
    {
        return new LambdaQueryWrapper<AuthCorp>()
                .like(corp.getCorpName() != null, AuthCorp::getCorpName, corp.getCorpName());
    }

    /**
     * 新增公司信息，自动设置创建时间
     *
     * @param corp 公司信息
     * @return 受影响的行数
     */
    @Override
    public int insertApiCorp(AuthCorp corp)
    {
        corp.setCreateBy(SecurityUtils.getUserId());
        corp.setGmtCreate(DateUtils.getNowDate());
        corp.setUpdateBy(SecurityUtils.getUserId());
        corp.setGmtModified(DateUtils.getNowDate());
        return apiCorpMapper.insert(corp);
    }

    /**
     * 修改公司信息，自动设置更新时间
     *
     * @param corp 公司信息
     * @return 受影响的行数
     */
    @Override
    public int updateApiCorp(AuthCorp corp)
    {
        corp.setUpdateBy(SecurityUtils.getUserId());
        corp.setGmtModified(DateUtils.getNowDate());
        return apiCorpMapper.updateById(corp);
    }

    /**
     * 批量删除公司信息
     *
     * @param ids 需要删除的公司主键ID数组
     * @return 受影响的行数
     */
    @Override
    public int deleteApiCorpByIds(Long[] ids)
    {
        return apiCorpMapper.deleteByIds(List.of(ids));
    }

    /**
     * 删除单个公司信息
     *
     * @param id 公司主键ID
     * @return 受影响的行数
     */
    @Override
    public int deleteApiCorpById(Long id)
    {
        return apiCorpMapper.deleteById(id);
    }

    /**
     * 查询公司信息选择器列表（精简字段，仅返回 id 和 corpName）
     *
     * @return 精简的公司信息集合
     */
    @Override
    public List<AuthCorp> selectApiCorpOptions()
    {
        return apiCorpMapper.selectList(new LambdaQueryWrapper<AuthCorp>()
                .select(AuthCorp::getId, AuthCorp::getCorpName));
    }
}
