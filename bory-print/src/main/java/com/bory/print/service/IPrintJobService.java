package com.bory.print.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.print.domain.PrintJob;
import com.bory.print.domain.dto.PrintReportRequest;

/**
 * 打印任务 服务层
 *
 * <p>任务号走编码中心（PRINT_JOB）；发起时校验模板已批准并快照模板版本与渲染参数，
 * 只有待打印可取消，已结束任务重打生成新记录并回指原任务。</p>
 *
 * @author bory
 */
public interface IPrintJobService
{
    /**
     * 分页查询打印任务
     */
    IPage<PrintJob> selectJobPage(Page<PrintJob> page, PrintJob query);

    /**
     * 任务详情
     */
    PrintJob selectJobById(Long id);

    /**
     * 创建打印任务
     */
    PrintJob createJob(PrintJob job);

    /**
     * 取消任务（仅待打印）
     */
    int cancelJob(Long id, String reason);

    /**
     * 上报打印结果（成功/失败）
     */
    int reportResult(Long id, PrintReportRequest request);

    /**
     * 上报打印结果（指定操作者，供匿名打印代理通道使用）
     */
    int reportResult(Long id, PrintReportRequest request, String operator);

    /**
     * 代理认领任务：待打印 → 已发送（原子更新，校验打印机归属代理）
     */
    PrintJob claimJob(Long id, String agentCode);

    /**
     * 代理可见的待打印任务（按代理绑定的启用打印机过滤，按创建时间升序）
     */
    List<PrintJob> selectAgentPendingJobs(String agentCode, int limit);

    /**
     * 重打（生成新任务并回指原任务）
     */
    PrintJob reprint(Long id);
}
