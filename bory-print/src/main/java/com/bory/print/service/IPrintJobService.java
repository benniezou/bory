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
 * 待打印/已发送可取消，已发送超时由回收任务退回待打印或置失败，
 * 已结束任务重打生成新记录并回指原任务。</p>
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
     * 来源单据读权限守卫（P4-054）：bizType 已登记映射时要求当前用户持有来源单据 query 权限，
     * 未登记的业务类型（通用/标签打印）不做校验，管理员放行
     */
    void requireSourceDocumentPermission(PrintJob job);

    /**
     * 取消任务（待打印/已发送均可取消，原子更新防与回报竞争；仅管理员或本人可操作，BORY-12-0326/0327）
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
     * 代理认领任务：待打印 → 已发送（原子更新，校验打印机归属代理；写入 claimed_at 供超时回收判定，BORY-12-0327）
     */
    PrintJob claimJob(Long id, String agentCode);

    /**
     * 代理通道任务归属守卫（P4-047）：任务必须已被当前代理认领，未认领或认领方不符返回 403
     */
    PrintJob requireClaimedByAgent(Long id, String agentCode);

    /**
     * 手动重派：已发送 → 待打印（原子更新，清除认领代理与 claimed_at；
     * 仅管理员或本人可操作，用于代理掉线后不等回收周期立即改派，BORY-12-0327）
     */
    int requeueJob(Long id, String reason);

    /**
     * SENT 悬挂回收（BORY-12-0327）：claimed_at 早于 bory.print.sent-timeout-minutes 阈值
     * 的已发送任务，未达重试上限的原子退回待打印（retry_count+1），达上限的置失败留痕。
     * 逐条 CAS（eq status=SENT + eq claimed_at），与迟到回报/并发回收互不覆盖，多实例幂等。
     *
     * @return 本轮实际处理（退回或置失败）的任务数
     */
    int reclaimTimeoutSentJobs();

    /**
     * 代理可见的待打印任务（按代理绑定的启用打印机过滤，按创建时间升序）
     */
    List<PrintJob> selectAgentPendingJobs(String agentCode, int limit);

    /**
     * 重打（生成新任务并回指原任务；仅管理员或本人可操作，BORY-12-0326）
     */
    PrintJob reprint(Long id);
}
