package com.bory.print.domain;

import java.math.BigDecimal;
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
 * 打印模板表 print_template
 * <p>受控文件：草稿(0) → 已批准(1) → 已作废(2)。同一 template_code 同时只允许一个草稿和一个已批准版本，
 * 批准新版本时旧版本自动作废，历史版本永久保留。html_content 是渲染产物，
 * design_json 只服务设计器二次编辑，渲染链路不读它。</p>
 *
 * @author bory
 */
@TableName("print_template")
public class PrintTemplate extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 草稿 */
    public static final String STAT_DRAFT = "0";

    /** 已批准 */
    public static final String STAT_APPROVED = "1";

    /** 已作废 */
    public static final String STAT_OBSOLETE = "2";

    /** HTML(XHTML) 模板 */
    public static final String TYPE_HTML = "H";

    /** DOCX 模板 */
    public static final String TYPE_DOCX = "D";

    /** 主键ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 模板编码 */
    private String templateCode;

    /** 模板名称 */
    private String templateName;

    /** 业务类型（PURCHASE_ORDER/PRODUCTION_WO/SHIPMENT_NOTE/LABEL……） */
    private String bizType;

    /** 模板类型：H=XHTML，D=DOCX */
    private String templateType;

    /** 纸张规格描述，如 A4 纵向 / 54x74 标签纸 */
    private String paperSize;

    /** 宽度(mm) */
    private BigDecimal widthMm;

    /** 高度(mm) */
    private BigDecimal heightMm;

    /** 渲染用 XHTML 片段 */
    private String htmlContent;

    /** 可视化设计器画布快照（JSON，仅设计器回显用） */
    private String designJson;

    /** 版本号（同编码自增） */
    private Integer version;

    /** 来源模板ID（升版时指向被替代的版本） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceId;

    /** 状态(0草稿 1已批准 2已作废) */
    private String stat;

    /** 生效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date effectiveDate;

    /** 批准人 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long approvedBy;

    /** 批准时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date approveTime;

    /** 删除标志(0有效 2已删) */
    @TableLogic
    private Integer delFlag;

    /**
     * 归一化模板类型，非法值回退 HTML
     */
    public static String normalizeType(String templateType)
    {
        return TYPE_DOCX.equals(templateType) ? TYPE_DOCX : TYPE_HTML;
    }

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getTemplateCode()
    {
        return templateCode;
    }

    public void setTemplateCode(String templateCode)
    {
        this.templateCode = templateCode;
    }

    public String getTemplateName()
    {
        return templateName;
    }

    public void setTemplateName(String templateName)
    {
        this.templateName = templateName;
    }

    public String getBizType()
    {
        return bizType;
    }

    public void setBizType(String bizType)
    {
        this.bizType = bizType;
    }

    public String getTemplateType()
    {
        return templateType;
    }

    public void setTemplateType(String templateType)
    {
        this.templateType = templateType;
    }

    public String getPaperSize()
    {
        return paperSize;
    }

    public void setPaperSize(String paperSize)
    {
        this.paperSize = paperSize;
    }

    public BigDecimal getWidthMm()
    {
        return widthMm;
    }

    public void setWidthMm(BigDecimal widthMm)
    {
        this.widthMm = widthMm;
    }

    public BigDecimal getHeightMm()
    {
        return heightMm;
    }

    public void setHeightMm(BigDecimal heightMm)
    {
        this.heightMm = heightMm;
    }

    public String getHtmlContent()
    {
        return htmlContent;
    }

    public void setHtmlContent(String htmlContent)
    {
        this.htmlContent = htmlContent;
    }

    public String getDesignJson()
    {
        return designJson;
    }

    public void setDesignJson(String designJson)
    {
        this.designJson = designJson;
    }

    public Integer getVersion()
    {
        return version;
    }

    public void setVersion(Integer version)
    {
        this.version = version;
    }

    public Long getSourceId()
    {
        return sourceId;
    }

    public void setSourceId(Long sourceId)
    {
        this.sourceId = sourceId;
    }

    public String getStat()
    {
        return stat;
    }

    public void setStat(String stat)
    {
        this.stat = stat;
    }

    public Date getEffectiveDate()
    {
        return effectiveDate;
    }

    public void setEffectiveDate(Date effectiveDate)
    {
        this.effectiveDate = effectiveDate;
    }

    public Long getApprovedBy()
    {
        return approvedBy;
    }

    public void setApprovedBy(Long approvedBy)
    {
        this.approvedBy = approvedBy;
    }

    public Date getApproveTime()
    {
        return approveTime;
    }

    public void setApproveTime(Date approveTime)
    {
        this.approveTime = approveTime;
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
