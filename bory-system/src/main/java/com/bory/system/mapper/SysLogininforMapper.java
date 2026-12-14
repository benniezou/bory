package com.bory.system.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.system.domain.SysLogininfor;

/**
 * 系统访问日志情况信息 数据层
 * <p>
 * 有意不绑 BaseMapper：sys_logininfor 只有 login_time，缺 create_by/update_by/update_time/remark
 * 这几列，而实体继承 BaseEntity，MP 自动 SQL 会把不存在的列拼进 insert/select。
 * 写入继续走 XML 单条 insert，分页只把 IPage 放进方法签名让拦截器改写 SQL。
 * 
 * @author bory
 */
public interface SysLogininforMapper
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
     * 分页查询系统登录日志集合
     * <p>
     * page 必须是**第一个**参数：MP 的分页拦截器只在方法签名里出现 IPage 时才改写 SQL；
     * 查询对象要加 @Param，否则多参数被打成 ParamMap，XML 里的裸属性名解析不到、
     * test 条件静默恒假（闸门 R27）。selectLogininforList 保留给导出不分页用。
     */
    public List<SysLogininfor> selectLogininforPage(IPage<SysLogininfor> page, @Param("logininfor") SysLogininfor logininfor);

    /**
     * 批量删除系统登录日志
     * 
     * @param infoIds 需要删除的登录日志ID
     * @return 结果
     */
    public int deleteLogininforByIds(Long[] infoIds);

    /**
     * 删除保留期之前的登录日志（单批上限 limit，供服务层循环分批）
     *
     * @param cutoffDays 保留天数（只删该天数之前的行）
     * @param limit 单批删除上限
     * @return 删除行数
     */
    public int cleanLogininforBefore(@Param("cutoffDays") int cutoffDays, @Param("limit") int limit);
}
