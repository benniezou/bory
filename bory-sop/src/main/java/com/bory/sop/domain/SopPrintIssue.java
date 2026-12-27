package com.bory.sop.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.util.Date;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
/**
 * SOP受控打印发放/回收台账 sop_print_issue（规格 §3.1.14）。
 */
@TableName("sop_print_issue")
public class SopPrintIssue extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID，应用层 ASSIGN_ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 打印批次号，编码中心 SOP_PRINT；uk(print_no,copy_no) */
    private String printNo;

    /** 打印的版本ID（域内FK） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopVersionId;

    /** 份号 */
    private String copyNo;

    /** 水印文本（份号+领用人+时间） */
    private String watermarkText;

    /** 领用人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long issuedTo;

    /** 发放时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date issuedAt;

    /** 发放操作人 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long issuedBy;

    /** 回收人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long recoveredBy;

    /** 回收时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date recoveredAt;

    /** 状态：ISSUED/RECOVERED/LOST（字典 sop_print_status） */
    private String recoverStatus;

    /** bory-print 打印任务ID（跨模块引用列） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long printJobId;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private Integer isDeleted;

    /** 乐观锁版本号 */
    @Version
    private Integer version;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getPrintNo()
    {
        return printNo;
    }

    public void setPrintNo(String printNo)
    {
        this.printNo = printNo;
    }
    public Long getSopVersionId()
    {
        return sopVersionId;
    }

    public void setSopVersionId(Long sopVersionId)
    {
        this.sopVersionId = sopVersionId;
    }
    public String getCopyNo()
    {
        return copyNo;
    }

    public void setCopyNo(String copyNo)
    {
        this.copyNo = copyNo;
    }
    public String getWatermarkText()
    {
        return watermarkText;
    }

    public void setWatermarkText(String watermarkText)
    {
        this.watermarkText = watermarkText;
    }
    public Long getIssuedTo()
    {
        return issuedTo;
    }

    public void setIssuedTo(Long issuedTo)
    {
        this.issuedTo = issuedTo;
    }
    public Date getIssuedAt()
    {
        return issuedAt;
    }

    public void setIssuedAt(Date issuedAt)
    {
        this.issuedAt = issuedAt;
    }
    public Long getIssuedBy()
    {
        return issuedBy;
    }

    public void setIssuedBy(Long issuedBy)
    {
        this.issuedBy = issuedBy;
    }
    public Long getRecoveredBy()
    {
        return recoveredBy;
    }

    public void setRecoveredBy(Long recoveredBy)
    {
        this.recoveredBy = recoveredBy;
    }
    public Date getRecoveredAt()
    {
        return recoveredAt;
    }

    public void setRecoveredAt(Date recoveredAt)
    {
        this.recoveredAt = recoveredAt;
    }
    public String getRecoverStatus()
    {
        return recoverStatus;
    }

    public void setRecoverStatus(String recoverStatus)
    {
        this.recoverStatus = recoverStatus;
    }
    public Long getPrintJobId()
    {
        return printJobId;
    }

    public void setPrintJobId(Long printJobId)
    {
        this.printJobId = printJobId;
    }
    public Integer getIsDeleted()
    {
        return isDeleted;
    }

    public void setIsDeleted(Integer isDeleted)
    {
        this.isDeleted = isDeleted;
    }

    public Integer getVersion()
    {
        return version;
    }

    public void setVersion(Integer version)
    {
        this.version = version;
    }
}
