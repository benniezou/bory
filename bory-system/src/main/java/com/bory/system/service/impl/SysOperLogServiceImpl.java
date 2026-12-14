package com.bory.system.service.impl;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.common.exception.ServiceException;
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
    /** 日志留存天数下限，防止误清空 */
    private static final int MIN_RETENTION_DAYS = 30;
    /** 日志留存天数上限 */
    private static final int MAX_RETENTION_DAYS = 3650;
    /** 单批删除行数，避免长事务锁表 */
    private static final int CLEAN_BATCH_SIZE = 5000;
    /** 单请求最多批数，防止无限删除 */
    private static final int MAX_CLEAN_ROUNDS = 200;

    private static final Logger log = LoggerFactory.getLogger(SysOperLogServiceImpl.class);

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
     * 清理保留期之前的操作日志（分批删除，只删不整表清空）
     */
    @Override
    public int cleanOperLog(int retentionDays)
    {
        if (retentionDays < MIN_RETENTION_DAYS || retentionDays > MAX_RETENTION_DAYS)
        {
            throw new ServiceException("日志留存天数必须在 " + MIN_RETENTION_DAYS + "~" + MAX_RETENTION_DAYS + " 天之间");
        }
        int total = 0;
        for (int round = 0; round < MAX_CLEAN_ROUNDS; round++)
        {
            int deleted = operLogMapper.cleanOperLogBefore(retentionDays, CLEAN_BATCH_SIZE);
            if (deleted <= 0)
            {
                break;
            }
            total += deleted;
        }
        log.info("操作日志按期清理完成：retentionDays={}，deletedRows={}", retentionDays, total);
        return total;
    }
}
