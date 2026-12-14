package com.bory.system.service.impl;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.common.exception.ServiceException;
import com.bory.system.domain.SysLogininfor;
import com.bory.system.mapper.SysLogininforMapper;
import com.bory.system.service.ISysLogininforService;

/**
 * 系统访问日志情况信息 服务层处理
 * <p>
 * 有意不继承 ServiceImpl<SysLogininforMapper, SysLogininfor>：ServiceImpl 的泛型上界是
 * M extends BaseMapper&lt;T&gt;，而 SysLogininforMapper 因 sys_logininfor 缺审计列被豁免掉
 * BaseMapper（见闸门 R09 的 NO_BASE_MAPPER），绑上来直接编译不过。
 * 本服务只有写入/删除/清空，不使用 MP 的 IService 批量契约。
 * 
 * @author bory
 */
@Service
public class SysLogininforServiceImpl implements ISysLogininforService
{
    /** 日志留存天数下限，防止误清空 */
    private static final int MIN_RETENTION_DAYS = 30;
    /** 日志留存天数上限 */
    private static final int MAX_RETENTION_DAYS = 3650;
    /** 单批删除行数，避免长事务锁表 */
    private static final int CLEAN_BATCH_SIZE = 5000;
    /** 单请求最多批数，防止无限删除 */
    private static final int MAX_CLEAN_ROUNDS = 200;

    private static final Logger log = LoggerFactory.getLogger(SysLogininforServiceImpl.class);

    @Autowired
    private SysLogininforMapper logininforMapper;

    /**
     * 新增系统登录日志
     * 
     * @param logininfor 访问日志对象
     */
    @Override
    public void insertLogininfor(SysLogininfor logininfor)
    {
        logininforMapper.insertLogininfor(logininfor);
    }

    /**
     * 查询系统登录日志集合
     * 
     * @param logininfor 访问日志对象
     * @return 登录记录集合
     */
    @Override
    public List<SysLogininfor> selectLogininforList(SysLogininfor logininfor)
    {
        return logininforMapper.selectLogininforList(logininfor);
    }

    /**
     * 分页查询：records 回填到 page 上，total 由拦截器的 count 查询算出
     */
    @Override
    public IPage<SysLogininfor> selectLogininforPage(IPage<SysLogininfor> page, SysLogininfor logininfor)
    {
        page.setRecords(logininforMapper.selectLogininforPage(page, logininfor));
        return page;
    }

    /**
     * 批量删除系统登录日志
     * 
     * @param infoIds 需要删除的登录日志ID
     * @return 结果
     */
    @Override
    public int deleteLogininforByIds(Long[] infoIds)
    {
        return logininforMapper.deleteLogininforByIds(infoIds);
    }

    /**
     * 清理保留期之前的登录日志（分批删除，只删不整表清空）
     */
    @Override
    public int cleanLogininfor(int retentionDays)
    {
        if (retentionDays < MIN_RETENTION_DAYS || retentionDays > MAX_RETENTION_DAYS)
        {
            throw new ServiceException("日志留存天数必须在 " + MIN_RETENTION_DAYS + "~" + MAX_RETENTION_DAYS + " 天之间");
        }
        int total = 0;
        for (int round = 0; round < MAX_CLEAN_ROUNDS; round++)
        {
            int deleted = logininforMapper.cleanLogininforBefore(retentionDays, CLEAN_BATCH_SIZE);
            if (deleted <= 0)
            {
                break;
            }
            total += deleted;
        }
        log.info("登录日志按期清理完成：retentionDays={}，deletedRows={}", retentionDays, total);
        return total;
    }
}
