package com.bory.system.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.system.domain.SysLogininfor;

/**
 * 系统访问日志情况信息 服务层
 * 
 * @author bory
 */
public interface ISysLogininforService
{
    /**
     * 新增系统登录日志
     * 
     * @param logininfor 访问日志对象
     */
    public void insertLogininfor(SysLogininfor logininfor);

    /**
     * 查询系统登录日志集合
     * 
     * @param logininfor 访问日志对象
     * @return 登录记录集合
     */
    public List<SysLogininfor> selectLogininforList(SysLogininfor logininfor);

    /**
     * 分页查询登录日志集合（page 透传到 Mapper，拦截器在此改写 SQL）
     */
    public IPage<SysLogininfor> selectLogininforPage(IPage<SysLogininfor> page, SysLogininfor logininfor);

    /**
     * 批量删除系统登录日志
     * 
     * @param infoIds 需要删除的登录日志ID
     * @return 结果
     */
    public int deleteLogininforByIds(Long[] infoIds);

    /**
     * 清理保留期之前的登录日志（分批删除）
     *
     * @param retentionDays 保留天数（30~3650）
     * @return 删除行数
     */
    public int cleanLogininfor(int retentionDays);
}
