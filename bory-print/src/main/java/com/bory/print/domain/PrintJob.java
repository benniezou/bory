package com.bory.print.domain;

import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 打印任务表 print_job
 * <p>业务模块按「模板 + 业务单据 + 渲染参数」创建任务，任务号走编码中心（PRINT_JOB）。
 * 状态流转：待打印(0) → 已发送(1) → 成功(2)/失败(3)，待打印/已发送可取消(4)；
 * 已发送超时未回报由回收任务按 claimed_at 退回待打印（计 retry_count，超上限置失败）；
 * 重打生成新任务并回指原任务，参数快照与模板版本一并留存，保证历史可复现。</p>
 *
 * @author bory
 */
@TableName("print_job")
public class PrintJob extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 待打印 */
    public static final String STAT_QUEUED = "0";

    /** 已发送（打印代理已取走） */
    public static final String STAT_SENT = "1";

    /** 打印成功 */
    public static final String STAT_SUCCESS = "2";

    /** 打印失败 */
    public static final String STAT_FAILED = "3";

    /** 已取消 */
    public static final String STAT_CANCELLED = "4";

    /** 是重打任务 */
    public static final String REPRINT_YES = "1";

    /** 非重打任务 */
    public static final String REPRINT_NO = "0";

    /** 主键ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 打印任务号（编码中心 PRINT_JOB） */
    private String jobNo;

    /** 使用的模板ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long templateId;

    /** 模板编码 */
    private String templateCode;

    /** 模板版本（快照，渲染按此版本复现） */
    private Integer templateVersion;

    /** 业务类型 */
    private String bizType;

    /** 业务单据ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bizId;

    /** 业务单号 */
    private String bizNo;

    /** 渲染参数快照（JSON） */
    private String paramsJson;

    /** 打印份数 */
    private Integer copies;

    /** 目标打印机编码 */
    private String printerCode;

    /** 执行打印的代理编码 */
    private String agentCode;

    /** 状态(0待打印 1已发送 2成功 3失败 4已取消) */
    private String status;

    /** 代理认领时间（0→1 成功时写入；SENT 超时回收的判定基准，BORY-12-0327） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date claimedAt;

    /** SENT 超时退回次数（达上限后回收置失败，BORY-12-0327） */
    private Integer retryCount;

    /** 失败信息 */
    private String errorMsg;

    /** 发起人 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long printBy;

    /** 打印完成时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date printTime;

    /** 是否重打(0否 1是) */
    private String reprintFlag;

    /** 原任务ID（重打时回指） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long originJobId;

    /** 归档 PDF 路径（渲染引擎接入后写入） */
    private String pdfPath;

    /** 归档 PDF SHA-256 */
    private String pdfSha256;

    /** 删除标志(0有效 2已删) */
    @TableLogic
    private Integer delFlag;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getJobNo()
    {
        return jobNo;
    }

    public void setJobNo(String jobNo)
    {
        this.jobNo = jobNo;
    }

    public Long getTemplateId()
    {
        return templateId;
    }

    public void setTemplateId(Long templateId)
    {
        this.templateId = templateId;
    }

    public String getTemplateCode()
    {
        return templateCode;
    }

    public void setTemplateCode(String templateCode)
    {
        this.templateCode = templateCode;
    }

    public Integer getTemplateVersion()
    {
        return templateVersion;
    }

    public void setTemplateVersion(Integer templateVersion)
    {
        this.templateVersion = templateVersion;
    }

    public String getBizType()
    {
        return bizType;
    }

    public void setBizType(String bizType)
    {
        this.bizType = bizType;
    }

    public Long getBizId()
    {
        return bizId;
    }

    public void setBizId(Long bizId)
    {
        this.bizId = bizId;
    }

    public String getBizNo()
    {
        return bizNo;
    }

    public void setBizNo(String bizNo)
    {
        this.bizNo = bizNo;
    }

    public String getParamsJson()
    {
        return paramsJson;
    }

    public void setParamsJson(String paramsJson)
    {
        this.paramsJson = paramsJson;
    }

    public Integer getCopies()
    {
        return copies;
    }

    public void setCopies(Integer copies)
    {
        this.copies = copies;
    }

    public String getPrinterCode()
    {
        return printerCode;
    }

    public void setPrinterCode(String printerCode)
    {
        this.printerCode = printerCode;
    }

    public String getAgentCode()
    {
        return agentCode;
    }

    public void setAgentCode(String agentCode)
    {
        this.agentCode = agentCode;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public Date getClaimedAt()
    {
        return claimedAt;
    }

    public void setClaimedAt(Date claimedAt)
    {
        this.claimedAt = claimedAt;
    }

    public Integer getRetryCount()
    {
        return retryCount;
    }

    public void setRetryCount(Integer retryCount)
    {
        this.retryCount = retryCount;
    }

    public String getErrorMsg()
    {
        return errorMsg;
    }

    public void setErrorMsg(String errorMsg)
    {
        this.errorMsg = errorMsg;
    }

    public Long getPrintBy()
    {
        return printBy;
    }

    public void setPrintBy(Long printBy)
    {
        this.printBy = printBy;
    }

    public Date getPrintTime()
    {
        return printTime;
    }

    public void setPrintTime(Date printTime)
    {
        this.printTime = printTime;
    }

    public String getReprintFlag()
    {
        return reprintFlag;
    }

    public void setReprintFlag(String reprintFlag)
    {
        this.reprintFlag = reprintFlag;
    }

    public Long getOriginJobId()
    {
        return originJobId;
    }

    public void setOriginJobId(Long originJobId)
    {
        this.originJobId = originJobId;
    }

    public String getPdfPath()
    {
        return pdfPath;
    }

    public void setPdfPath(String pdfPath)
    {
        this.pdfPath = pdfPath;
    }

    public String getPdfSha256()
    {
        return pdfSha256;
    }

    public void setPdfSha256(String pdfSha256)
    {
        this.pdfSha256 = pdfSha256;
    }

    public Integer getDelFlag()
    {
        return delFlag;
    }

    public void setDelFlag(Integer delFlag)
    {
        this.delFlag = delFlag;
    }
}
