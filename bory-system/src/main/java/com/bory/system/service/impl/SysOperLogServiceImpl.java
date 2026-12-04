package com.bory.system.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.system.domain.SysOperLog;
import com.bory.system.mapper.SysOperLogMapper;
import com.bory.system.service.ISysOperLogService;

/**
 * 操作日志 服务层处理
 * <p>
 * 有意不继承 ServiceImpl<SysOperLogMapper, SysOperLog>：ServiceImpl 的泛型上界是
 * M extends BaseMapper&lt;T&gt;，而 SysOperLogMapper 因 sys_oper_log 缺审计列被豁免掉
 * BaseMapper（见闸门 R09 的 NO_BASE_MAPPER），绑上来直接编译不过。
 * 本服务只有写入/删除/清空，不使用 MP 的 IService 批量契约。
 * 
 * @author bory
 */
@Service
public class SysOperLogServiceImpl implements ISysOperLogService
{
    @Autowired
    private SysOperLogMapper operLogMapper;

    /**
     * 新增操作日志
     * 
     * @param operLog 操作日志对象
     */
    @Override
    public void insertOperlog(SysOperLog operLog)
    {
        operLogMapper.insertOperlog(operLog);
    }

    /**
     * 查询系统操作日志集合
     * 
     * @param operLog 操作日志对象
     * @return 操作日志集合
     */
    @Override
    public List<SysOperLog> selectOperLogList(SysOperLog operLog)
    {
        return operLogMapper.selectOperLogList(operLog);
    }

    /**
     * 分页查询：records 回填到 page 上，total 由拦截器的 count 查询算出
     */
    @Override
    public IPage<SysOperLog> selectOperLogPage(IPage<SysOperLog> page, SysOperLog operLog)
    {
        page.setRecords(operLogMapper.selectOperLogPage(page, operLog));
        return page;
    }

    /**
     * 批量删除系统操作日志
     * 
     * @param operIds 需要删除的操作日志ID
     * @return 结果
     */
    @Override
    public int deleteOperLogByIds(Long[] operIds)
    {
        return operLogMapper.deleteOperLogByIds(operIds);
    }

    /**
     * 查询操作日志详细
     * 
     * @param operId 操作ID
     * @return 操作日志对象
     */
    @Override
    public SysOperLog selectOperLogById(Long operId)
    {
        return operLogMapper.selectOperLogById(operId);
    }

    /**
     * 清空操作日志
     */
    @Override
    public void cleanOperLog()
    {
        operLogMapper.cleanOperLog();
    }
}
