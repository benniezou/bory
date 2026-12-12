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
     * 分页查询打印任务（归属收敛，BORY-12-0326）：非管理员强制只列本人发起的任务
     */
    IPage<PrintJob> selectJobPage(Page<PrintJob> page, PrintJob query);

    /**
     * 任务详情
     */
    PrintJob selectJobById(Long id);

    /**
     * 任务详情（归属收敛，BORY-12-0326）：仅管理员或任务发起人本人可查，
     * 其余一律按「不存在或已删除」处理，不区分他人任务的存在性
     */
    PrintJob selectAccessibleJobById(Long id);

    /**
     * 创建打印任务
     */
    PrintJob createJob(PrintJob job);

    /**
     * 取消任务（仅待打印；仅管理员或本人可操作，BORY-12-0326）
     */
    int cancelJob(Long id, String reason);

    /**
     * 上报打印结果（成功/失败；仅管理员或本人可操作，BORY-12-0326）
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
     * 重打（生成新任务并回指原任务；仅管理员或本人可操作，BORY-12-0326）
     */
    PrintJob reprint(Long id);
}
