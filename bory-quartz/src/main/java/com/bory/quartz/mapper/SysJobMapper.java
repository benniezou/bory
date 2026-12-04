package com.bory.quartz.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.quartz.domain.SysJob;

/**
 * 调度任务信息 数据层
 * 
 * @author bory
 */
public interface SysJobMapper extends BaseMapper<SysJob>
{
    /**
     * 查询调度任务日志集合
     * 
     * @param job 调度信息
     * @return 操作日志集合
     */
    public List<SysJob> selectJobList(SysJob job);

    /**
     * 分页查询调度任务列表
     * <p>
     * page 必须是**第一个**参数：MP 的分页拦截器只在方法签名里出现 IPage 时才改写 SQL，
     * 少了它这条就是全表查询且不报错。查询对象要加 @Param：多参数方法会被打包成 ParamMap，
     * XML 里的裸属性名解析不到、test 条件静默恒假（闸门 R27）。
     * selectJobList 保留给导出不分页用。
     */
    public List<SysJob> selectJobPage(IPage<SysJob> page, @Param("job") SysJob job);

    /**
     * 查询所有调度任务
     * 
     * @return 调度任务列表
     */
    public List<SysJob> selectJobAll();

    /**
     * 通过调度ID查询调度任务信息
     * 
     * @param jobId 调度ID
     * @return 角色对象信息
     */
    public SysJob selectJobById(Long jobId);

    /**
     * 按任务组名 + 任务名精确查询
     *
     * @param jobGroup 任务组名
     * @param jobName 任务名称
     * @return 调度任务
     */
    public SysJob selectJobByGroupAndName(@Param("jobGroup") String jobGroup, @Param("jobName") String jobName);

    /**
     * 通过调度ID删除调度任务信息
     * 
     * @param jobId 调度ID
     * @return 结果
     */
    public int deleteJobById(Long jobId);

    /**
     * 批量删除调度任务信息
     * 
     * @param ids 需要删除的数据ID
     * @return 结果
     */
    public int deleteJobByIds(Long[] ids);

    /**
     * 修改调度任务信息
     * 
     * @param job 调度任务信息
     * @return 结果
     */
    public int updateJob(SysJob job);

    /**
     * 新增调度任务信息
     * 
     * @param job 调度任务信息
     * @return 结果
     */
    public int insertJob(SysJob job);
}
