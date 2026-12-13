package com.bory.print.service.impl;

import java.security.SecureRandom;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.print.config.PrintProperties;
import com.bory.print.domain.PrintJob;
import com.bory.print.domain.PrintPrinter;
import com.bory.print.domain.PrintTemplate;
import com.bory.print.domain.dto.PrintReportRequest;
import com.bory.print.mapper.PrintJobMapper;
import com.bory.print.service.IPrintJobService;
import com.bory.print.service.IPrintPrinterService;
import com.bory.print.service.IPrintTemplateService;
import com.bory.print.util.PrintArchivePaths;
import com.bory.print.util.PrintBizPermissions;
import com.bory.system.service.IBusinessCodeService;

/**
 * 打印任务 服务实现
 *
 * @author bory
 */
@Service
public class PrintJobServiceImpl implements IPrintJobService
{
    /** 打印任务号规则（sys_code_rule.rule_code） */
    private static final String RULE_PRINT_JOB = "PRINT_JOB";

    /** jobNo 随机段字符集（去混淆集：无 I/O/0/1，BORY-12-0326 防日内序号枚举） */
    private static final char[] JOB_NO_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

    private static final SecureRandom JOB_NO_RANDOM = new SecureRandom();

    /** SENT 超时回收的操作者留痕（BORY-12-0327） */
    private static final String OPERATOR_RECLAIM = "system:reclaim";

    /** 单轮回收扫描上限：悬挂积压时分轮消化，避免长事务（BORY-12-0327） */
    private static final int RECLAIM_BATCH_LIMIT = 200;

    @Autowired
    private PrintJobMapper printJobMapper;

    @Autowired
    private IPrintTemplateService printTemplateService;

    @Autowired
    private IPrintPrinterService printPrinterService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private PrintProperties printProperties;

    @Override
    public IPage<PrintJob> selectJobPage(Page<PrintJob> page, PrintJob query)
    {
        LambdaQueryWrapper<PrintJob> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.isNotEmpty(query.getJobNo()), PrintJob::getJobNo, query.getJobNo());
        wrapper.like(StringUtils.isNotEmpty(query.getBizNo()), PrintJob::getBizNo, query.getBizNo());
        wrapper.eq(StringUtils.isNotEmpty(query.getTemplateCode()), PrintJob::getTemplateCode, query.getTemplateCode());
        wrapper.eq(StringUtils.isNotEmpty(query.getPrinterCode()), PrintJob::getPrinterCode, query.getPrinterCode());
        wrapper.eq(StringUtils.isNotEmpty(query.getBizType()), PrintJob::getBizType, query.getBizType());
        wrapper.eq(StringUtils.isNotEmpty(query.getStatus()), PrintJob::getStatus, query.getStatus());
        // 归属收敛（BORY-12-0326）：非管理员仅可见本人发起的任务，客户端传入 printBy 不放大可见面
        if (!SecurityUtils.isAdmin())
        {
            wrapper.eq(PrintJob::getPrintBy, SecurityUtils.getUserId());
        }
        wrapper.orderByDesc(PrintJob::getGmtCreate);
        return printJobMapper.selectPage(page, wrapper);
    }

    @Override
    public PrintJob selectJobById(Long id)
    {
        return printJobMapper.selectById(id);
    }

    @Override
    public PrintJob selectAccessibleJobById(Long id)
    {
        PrintJob job = requireJob(id);
        requireAccessible(job);
        return job;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PrintJob createJob(PrintJob job)
    {
        PrintTemplate template = resolveApprovedTemplate(job);
        if (StringUtils.isNotEmpty(job.getPrinterCode()))
        {
            PrintPrinter printer = printPrinterService.selectPrinterByCode(job.getPrinterCode());
            if (printer == null)
            {
                throw new ServiceException("打印机不存在：" + job.getPrinterCode());
            }
            if (!PrintPrinter.STATUS_ENABLED.equals(printer.getStatus()))
            {
                throw new ServiceException("打印机已停用：" + job.getPrinterCode());
            }
        }
        job.setId(null);
        job.setJobNo(nextJobNo());
        job.setTemplateId(template.getId());
        job.setTemplateCode(template.getTemplateCode());
        job.setTemplateVersion(template.getVersion());
        job.setBizType(StringUtils.isNotEmpty(job.getBizType()) ? job.getBizType() : template.getBizType());
        // P4-054：业务打印必须持有来源单据查询权限（管理员经 *:*:* 放行）
        requireSourceDocumentPermission(job);
        job.setCopies(job.getCopies() == null || job.getCopies() < 1 ? 1 : job.getCopies());
        job.setStatus(PrintJob.STAT_QUEUED);
        job.setReprintFlag(PrintJob.REPRINT_NO);
        job.setOriginJobId(null);
        job.setAgentCode(null);
        job.setClaimedAt(null);
        job.setRetryCount(0);
        job.setErrorMsg(null);
        job.setPrintBy(SecurityUtils.getUserId());
        job.setPrintTime(null);
        job.setDelFlag(0);
        job.setCreateBy(SecurityUtils.getUsername());
        job.setUpdateBy(SecurityUtils.getUsername());
        printJobMapper.insert(job);
        return job;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cancelJob(Long id, String reason)
    {
        PrintJob job = requireJob(id);
        requireAccessible(job);
        // 取消面扩到已发送（BORY-12-0327）：代理崩溃/掉线导致的悬挂任务可直接取消，
        // 不再只能人工改库；CAS eq 观测状态防止覆盖并发的代理回报
        if (!PrintJob.STAT_QUEUED.equals(job.getStatus()) && !PrintJob.STAT_SENT.equals(job.getStatus()))
        {
            throw new ServiceException("仅待打印/已发送任务可取消");
        }
        LambdaUpdateWrapper<PrintJob> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PrintJob::getId, id)
                .eq(PrintJob::getStatus, job.getStatus())
                .set(PrintJob::getStatus, PrintJob.STAT_CANCELLED)
                .set(StringUtils.isNotEmpty(reason), PrintJob::getRemark, reason)
                .set(PrintJob::getUpdateBy, SecurityUtils.getUsername())
                .set(PrintJob::getGmtModified, new Date());
        if (printJobMapper.update(null, wrapper) == 0)
        {
            throw new ServiceException("任务状态已变更，取消失败（可能刚被回报）");
        }
        return 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int reportResult(Long id, PrintReportRequest request)
    {
        // 归属收敛（BORY-12-0326）：登录用户端仅本人（或管理员）可上报；代理通道走三参重载不受此限
        requireAccessible(requireJob(id));
        return reportResult(id, request, SecurityUtils.getUsername());
    }

    @Override
    public int reportResult(Long id, PrintReportRequest request, String operator)
    {
        PrintJob job = requireJob(id);
        if (!PrintJob.STAT_QUEUED.equals(job.getStatus()) && !PrintJob.STAT_SENT.equals(job.getStatus()))
        {
            throw new ServiceException("任务已结束，不能重复上报");
        }
        String status = request == null ? null : request.getStatus();
        if (!PrintJob.STAT_SUCCESS.equals(status) && !PrintJob.STAT_FAILED.equals(status))
        {
            throw new ServiceException("上报状态只能是 2(成功) 或 3(失败)");
        }
        job.setStatus(status);
        job.setErrorMsg(request.getErrorMsg());
        // 归档信息只在明确上报时覆盖：代理下载环节已回填的 pdfPath/pdfSha256 不被空值洗掉
        if (StringUtils.isNotEmpty(request.getPdfPath()))
        {
            // 路径穿越守卫（BORY-12-0324）：仅接受服务端归档生成的 yyyyMMdd/<任务号>.pdf 相对路径
            job.setPdfPath(PrintArchivePaths.requireArchiveRelative(request.getPdfPath(), job.getJobNo()));
        }
        if (StringUtils.isNotEmpty(request.getPdfSha256()))
        {
            job.setPdfSha256(request.getPdfSha256());
        }
        job.setPrintTime(new Date());
        touch(job, operator);
        return printJobMapper.updateById(job);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PrintJob claimJob(Long id, String agentCode)
    {
        if (StringUtils.isEmpty(agentCode))
        {
            throw new ServiceException("代理编码不能为空");
        }
        PrintJob job = requireJob(id);
        if (StringUtils.isNotEmpty(job.getPrinterCode()))
        {
            PrintPrinter printer = printPrinterService.selectPrinterByCode(job.getPrinterCode());
            if (printer == null)
            {
                throw new ServiceException("打印机不存在：" + job.getPrinterCode());
            }
            if (!PrintPrinter.STATUS_ENABLED.equals(printer.getStatus()))
            {
                throw new ServiceException("打印机已停用：" + job.getPrinterCode());
            }
            if (StringUtils.isNotEmpty(printer.getAgentCode()) && !agentCode.equals(printer.getAgentCode()))
            {
                throw new ServiceException("打印机「" + job.getPrinterCode() + "」不属于代理 " + agentCode);
            }
        }
        LambdaUpdateWrapper<PrintJob> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PrintJob::getId, id)
                .eq(PrintJob::getStatus, PrintJob.STAT_QUEUED)
                .set(PrintJob::getStatus, PrintJob.STAT_SENT)
                .set(PrintJob::getAgentCode, agentCode)
                // claimed_at 为超时回收判定基准（BORY-12-0327）：代理认领后崩溃/掉线不再永久悬挂
                .set(PrintJob::getClaimedAt, new Date())
                .set(PrintJob::getUpdateBy, operatorOf(agentCode))
                .set(PrintJob::getGmtModified, new Date());
        if (printJobMapper.update(null, wrapper) == 0)
        {
            throw new ServiceException("任务已被认领或不可认领（仅待打印可认领）");
        }
        if (StringUtils.isNotEmpty(job.getPrinterCode()))
        {
            printPrinterService.heartbeat(job.getPrinterCode(), operatorOf(agentCode));
        }
        return requireJob(id);
    }

    @Override
    public List<PrintJob> selectAgentPendingJobs(String agentCode, int limit)
    {
        if (StringUtils.isEmpty(agentCode))
        {
            throw new ServiceException("代理编码不能为空");
        }
        List<PrintPrinter> printers = printPrinterService.selectByAgent(agentCode);
        if (printers.isEmpty())
        {
            return Collections.emptyList();
        }
        List<String> printerCodes = printers.stream().map(PrintPrinter::getPrinterCode).toList();
        int capped = Math.max(1, Math.min(limit, 50));
        LambdaQueryWrapper<PrintJob> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PrintJob::getStatus, PrintJob.STAT_QUEUED)
                .in(PrintJob::getPrinterCode, printerCodes)
                .orderByAsc(PrintJob::getGmtCreate)
                .last("LIMIT " + capped);
        return printJobMapper.selectList(wrapper);
    }

    @Override
    public PrintJob requireClaimedByAgent(Long id, String agentCode)
    {
        PrintJob job = requireJob(id);
        if (StringUtils.isEmpty(agentCode) || StringUtils.isEmpty(job.getAgentCode())
                || !agentCode.equals(job.getAgentCode()))
        {
            throw new ServiceException("任务未被当前代理认领", HttpStatus.FORBIDDEN);
        }
        return job;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int requeueJob(Long id, String reason)
    {
        PrintJob job = requireJob(id);
        requireAccessible(job);
        if (!PrintJob.STAT_SENT.equals(job.getStatus()))
        {
            throw new ServiceException("仅已发送任务可重派");
        }
        // 手动重派与自动回收共用 CAS 口径（BORY-12-0327）：eq status=SENT 保证
        // 与代理迟到回报互斥；重派不占用超时重试预算（retry_count 不动）
        LambdaUpdateWrapper<PrintJob> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PrintJob::getId, id)
                .eq(PrintJob::getStatus, PrintJob.STAT_SENT)
                .set(PrintJob::getStatus, PrintJob.STAT_QUEUED)
                .set(PrintJob::getAgentCode, null)
                .set(PrintJob::getClaimedAt, null)
                .set(StringUtils.isNotEmpty(reason), PrintJob::getRemark, reason)
                .set(PrintJob::getUpdateBy, SecurityUtils.getUsername())
                .set(PrintJob::getGmtModified, new Date());
        if (printJobMapper.update(null, wrapper) == 0)
        {
            throw new ServiceException("任务状态已变更，重派失败（可能刚被回报或回收）");
        }
        return 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int reclaimTimeoutSentJobs()
    {
        long timeoutMillis = Math.max(1, printProperties.getSentTimeoutMinutes()) * 60_000L;
        Date threshold = new Date(System.currentTimeMillis() - timeoutMillis);
        int maxRetry = Math.max(0, printProperties.getClaimMaxRetry());
        LambdaQueryWrapper<PrintJob> query = new LambdaQueryWrapper<>();
        query.eq(PrintJob::getStatus, PrintJob.STAT_SENT)
                .isNotNull(PrintJob::getClaimedAt)
                .lt(PrintJob::getClaimedAt, threshold)
                .orderByAsc(PrintJob::getClaimedAt)
                .last("LIMIT " + RECLAIM_BATCH_LIMIT);
        List<PrintJob> stale = printJobMapper.selectList(query);
        int processed = 0;
        for (PrintJob job : stale)
        {
            int retried = job.getRetryCount() == null ? 0 : job.getRetryCount();
            LambdaUpdateWrapper<PrintJob> wrapper = new LambdaUpdateWrapper<>();
            // 逐条 CAS：status 仍为 SENT 且 claimed_at 未变才回收，
            // 并发实例/迟到回报抢先更新时本次跳过，多实例执行结果一致
            wrapper.eq(PrintJob::getId, job.getId())
                    .eq(PrintJob::getStatus, PrintJob.STAT_SENT)
                    .eq(PrintJob::getClaimedAt, job.getClaimedAt())
                    .set(PrintJob::getUpdateBy, OPERATOR_RECLAIM)
                    .set(PrintJob::getGmtModified, new Date());
            if (retried < maxRetry)
            {
                wrapper.set(PrintJob::getStatus, PrintJob.STAT_QUEUED)
                        .set(PrintJob::getAgentCode, null)
                        .set(PrintJob::getClaimedAt, null)
                        .set(PrintJob::getRetryCount, retried + 1)
                        .set(PrintJob::getErrorMsg, "代理认领后超时未回报，已退回待打印（超时回收 "
                                + (retried + 1) + "/" + maxRetry + "）");
            }
            else
            {
                wrapper.set(PrintJob::getStatus, PrintJob.STAT_FAILED)
                        .set(PrintJob::getClaimedAt, null)
                        .set(PrintJob::getErrorMsg, "代理认领后超时未回报，已达重试上限 "
                                + maxRetry + "，任务置失败；请重打或人工重派");
            }
            if (printJobMapper.update(null, wrapper) > 0)
            {
                processed++;
            }
        }
        return processed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PrintJob reprint(Long id)
    {
        PrintJob origin = requireJob(id);
        requireAccessible(origin);
        // P4-054：重打会复制来源单据参数快照，同样要求来源单据查询权限
        requireSourceDocumentPermission(origin);
        if (PrintJob.STAT_QUEUED.equals(origin.getStatus()) || PrintJob.STAT_SENT.equals(origin.getStatus()))
        {
            throw new ServiceException("任务尚未结束，不能重打");
        }
        PrintJob job = new PrintJob();
        job.setJobNo(nextJobNo());
        job.setTemplateId(origin.getTemplateId());
        job.setTemplateCode(origin.getTemplateCode());
        job.setTemplateVersion(origin.getTemplateVersion());
        job.setBizType(origin.getBizType());
        job.setBizId(origin.getBizId());
        job.setBizNo(origin.getBizNo());
        job.setParamsJson(origin.getParamsJson());
        job.setCopies(origin.getCopies());
        job.setPrinterCode(origin.getPrinterCode());
        job.setStatus(PrintJob.STAT_QUEUED);
        job.setClaimedAt(null);
        job.setRetryCount(0);
        job.setReprintFlag(PrintJob.REPRINT_YES);
        job.setOriginJobId(origin.getId());
        job.setPrintBy(SecurityUtils.getUserId());
        job.setDelFlag(0);
        job.setCreateBy(SecurityUtils.getUsername());
        job.setUpdateBy(SecurityUtils.getUsername());
        printJobMapper.insert(job);
        return job;
    }

    @Override
    public void requireSourceDocumentPermission(PrintJob job)
    {
        if (job == null || SecurityUtils.isAdmin())
        {
            return;
        }
        String permission = PrintBizPermissions.queryPermission(job.getBizType());
        if (StringUtils.isNotEmpty(permission) && !SecurityUtils.hasPermi(permission))
        {
            throw new ServiceException("无来源单据查询权限，不允许操作该打印单据", 403);
        }
    }

    /**
     * 模板解析：优先按 ID，其次按编码取当前已批准版本；未批准不允许发起打印
     */
    private PrintTemplate resolveApprovedTemplate(PrintJob job)
    {
        PrintTemplate template = null;
        if (job.getTemplateId() != null)
        {
            template = printTemplateService.selectTemplateById(job.getTemplateId());
        }
        else if (StringUtils.isNotEmpty(job.getTemplateCode()))
        {
            template = printTemplateService.selectActiveTemplate(job.getTemplateCode());
        }
        if (template == null)
        {
            throw new ServiceException("打印模板不存在");
        }
        if (!PrintTemplate.STAT_APPROVED.equals(template.getStat()))
        {
            throw new ServiceException("模板「" + template.getTemplateCode() + "」未批准，不能发起打印");
        }
        return template;
    }

    private PrintJob requireJob(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("打印任务ID不能为空");
        }
        PrintJob job = printJobMapper.selectById(id);
        if (job == null)
        {
            throw new ServiceException("打印任务不存在或已删除");
        }
        return job;
    }

    /**
     * 归属守卫（BORY-12-0326）：仅管理员或任务发起人本人可访问；
     * 他人任务与不存在任务共用「不存在或已删除」口径，不回显存在性差异。
     * 可见性口径按仓内惯例取「本人 + 管理员」（对齐 SysUploadFileServiceImpl.allowsDownload），
     * 未引入部门维度：print_job 无 dept_id 列，且跨部门可见性无既有产品口径支撑。
     */
    private void requireAccessible(PrintJob job)
    {
        if (SecurityUtils.isAdmin())
        {
            return;
        }
        Long userId = SecurityUtils.getUserId();
        if (userId == null || !userId.equals(job.getPrintBy()))
        {
            throw new ServiceException("打印任务不存在或已删除");
        }
    }

    /**
     * 任务号 = 编码中心日内序号 + 「-」+ 6 位随机段（BORY-12-0326）：
     * 日内序号可枚举，随机段使 jobNo 不可预测；list 的 like 查询与归档路径
     * （yyyyMMdd/&lt;jobNo&gt;.pdf）均以整串为准，前缀检索与代理取单链路不受影响。
     */
    private String nextJobNo()
    {
        return businessCodeService.generate(RULE_PRINT_JOB) + "-" + randomSuffix();
    }

    private static String randomSuffix()
    {
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++)
        {
            sb.append(JOB_NO_ALPHABET[JOB_NO_RANDOM.nextInt(JOB_NO_ALPHABET.length)]);
        }
        return sb.toString();
    }

    private void touch(PrintJob job, String operator)
    {
        job.setUpdateBy(operator);
        job.setGmtModified(new Date());
    }

    private String operatorOf(String agentCode)
    {
        return "agent:" + agentCode;
    }
}
