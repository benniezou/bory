package com.bory.print.service;

import com.bory.print.domain.PrintJob;

/**
 * 打印渲染 服务层
 *
 * <p>按任务快照的模板（已批准版本不可变）把 HTML 片段渲染为 PDF：{{字段}} 占位替换、
 * print-qr 占位生成二维码、print-logo 占位嵌入 LOGO，产物归档并回填 pdfPath/pdfSha256。</p>
 *
 * @author bory
 */
public interface IPrintRenderService
{
    /**
     * 渲染任务 PDF 并归档（总是重新生成），回填归档路径与 SHA-256
     *
     * @param operator 操作者（登录账号或 agent:&lt;编码&gt;），写入 updateBy
     */
    PrintJob renderJob(Long id, String operator);

    /**
     * 读取任务 PDF：归档存在直接返回，缺失时按需渲染并归档
     */
    byte[] loadPdf(Long id, String operator);
}
