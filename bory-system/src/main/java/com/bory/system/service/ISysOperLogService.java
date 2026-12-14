package com.bory.system.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.system.domain.SysOperLog;

/**
 * 操作日志 服务层
 * 
 * @author bory
 */
public interface ISysOperLogService
{
    /**
     * 新增操作日志
     * 
     * @param operLog 操作日志对象
     */
    public void insertOperlog(SysOperLog operLog);

    /**
     * 查询系统操作日志集合
     * 
     * @param operLog 操作日志对象
     * @return 操作日志集合
     */
    public List<SysOperLog> selectOperLogList(SysOperLog operLog);

    /**
     * 分页查询操作日志集合（page 透传到 Mapper，拦截器在此改写 SQL）
     */
    public IPage<SysOperLog> selectOperLogPage(IPage<SysOperLog> page, SysOperLog operLog);

    /**
     * 批量删除系统操作日志
     * 
     * @param operIds 需要删除的操作日志ID
     * @return 结果
     */
    public int deleteOperLogByIds(Long[] operIds);

    /**
     * 查询操作日志详细
     * 
     * @param operId 操作ID
     * @return 操作日志对象
     */
    public SysOperLog selectOperLogById(Long operId);

    /**
     * 清理保留期之前的操作日志（分批删除）
     *
     * @param retentionDays 保留天数（30~3650）
     * @return 删除行数
     */
    public int cleanOperLog(int retentionDays);
}
