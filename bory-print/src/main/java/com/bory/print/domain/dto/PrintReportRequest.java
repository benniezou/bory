package com.bory.print.domain.dto;

/**
 * 打印结果上报请求（代理/人工回报）
 *
 * @author bory
 */
public class PrintReportRequest
{
    /** 上报状态：2=打印成功，3=打印失败 */
    private String status;

    /** 失败信息（status=3 时填写） */
    private String errorMsg;

    /**
     * 归档 PDF 相对路径（可选；仅接受服务端归档生成的 yyyyMMdd/任务号.pdf，
     * 绝对路径、.. 穿越、非 .pdf 后缀一律拒绝，见 PrintArchivePaths）
     */
    private String pdfPath;

    /** 归档 PDF SHA-256 */
    private String pdfSha256;

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public String getErrorMsg()
    {
        return errorMsg;
    }

    public void setErrorMsg(String errorMsg)
    {
        this.errorMsg = errorMsg;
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
}
