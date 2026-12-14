package com.bory.system.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.system.domain.SysOperLog;

/**
 * 操作日志 数据层
 * <p>
 * 有意不绑 BaseMapper：sys_oper_log 只有 oper_time，缺 create_by/update_by/update_time/remark
 * 这几列，而实体继承 BaseEntity，MP 自动 SQL 会把它们拼进列清单（运行期 Unknown column）；
 * businessTypes 也只是查询用的虚拟数组，同样不是列。写入继续走 XML 单条 insert。
 * 
 * @author bory
 */
public interface SysOperLogMapper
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
     * 分页查询系统操作日志集合
     * <p>
     * page 必须是**第一个**参数：MP 的分页拦截器只在方法签名里出现 IPage 时才改写 SQL；
     * 查询对象要加 @Param，否则多参数被打成 ParamMap，XML 里的裸属性名解析不到、
     * test 条件静默恒假（闸门 R27）。selectOperLogList 保留给导出不分页用。
     */
    public List<SysOperLog> selectOperLogPage(IPage<SysOperLog> page, @Param("operLog") SysOperLog operLog);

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
     * 删除保留期之前的操作日志（单批上限 limit，供服务层循环分批）
     *
     * @param cutoffDays 保留天数（只删该天数之前的行）
     * @param limit 单批删除上限
     * @return 删除行数
     */
    public int cleanOperLogBefore(@Param("cutoffDays") int cutoffDays, @Param("limit") int limit);
}
