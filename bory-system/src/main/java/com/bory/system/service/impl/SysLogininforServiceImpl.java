package com.bory.system.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.metadata.IPage;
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
     * 清空系统登录日志
     */
    @Override
    public void cleanLogininfor()
    {
        logininforMapper.cleanLogininfor();
    }
}
