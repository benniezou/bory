package com.bory.sop.domain.dto;


/**
 * 受控打印发放请求（§3.1.14；权限唯一串 sop:print:issue）。
 */
public class SopPrintIssueRequest
{

    /** 打印版本ID */
    private Long versionId;

    /** 份号 */
    private String copyNo;

    /** 领用人 */
    private Long issuedTo;

    /** 水印文本（缺省自动=批次号+份号+领用人+时间） */
    private String watermarkText;

    /** bory-print 打印任务ID（可空） */
    private Long printJobId;

    public Long getVersionId()
    {
        return versionId;
    }

    public void setVersionId(Long versionId)
    {
        this.versionId = versionId;
    }

    public String getCopyNo()
    {
        return copyNo;
    }

    public void setCopyNo(String copyNo)
    {
        this.copyNo = copyNo;
    }

    public Long getIssuedTo()
    {
        return issuedTo;
    }

    public void setIssuedTo(Long issuedTo)
    {
        this.issuedTo = issuedTo;
    }

    public String getWatermarkText()
    {
        return watermarkText;
    }

    public void setWatermarkText(String watermarkText)
    {
        this.watermarkText = watermarkText;
    }

    public Long getPrintJobId()
    {
        return printJobId;
    }

    public void setPrintJobId(Long printJobId)
    {
        this.printJobId = printJobId;
    }
}
