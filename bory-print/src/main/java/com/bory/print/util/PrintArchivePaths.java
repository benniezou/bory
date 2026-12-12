package com.bory.print.util;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;

/**
 * 打印归档路径守卫（BORY-12-0324）
 *
 * <p>print_job.pdf_path 只允许存放服务端归档生成的相对路径
 * （{@code yyyyMMdd/<任务号>.pdf}，见 PrintRenderServiceImpl#archive）。
 * 本类把两端的防线收在一处：</p>
 * <ul>
 * <li>入库端 {@link #requireArchiveRelative}：结果上报携带的 pdfPath 必须与
 * 服务端归档布局完全一致（含任务号匹配），拒绝绝对路径、{@code ..} 穿越、
 * 反斜杠变体与任何非 .pdf 后缀；</li>
 * <li>读取端 {@link #resolveWithin}：历史脏数据兜底，normalize 后强制
 * 结果仍在 storage-path 之内且以 .pdf 结尾。</li>
 * </ul>
 *
 * <p>异常消息一律不回显路径原文，避免借报错探测服务器文件系统布局。</p>
 *
 * @author bory
 */
public final class PrintArchivePaths
{
    /** 服务端归档布局：一层日期目录 + 单个文件段 + .pdf 后缀 */
    private static final String ARCHIVE_LAYOUT_REGEX = "\\d{8}/[^/]+\\.pdf";

    private PrintArchivePaths()
    {
    }

    /**
     * 校验客户端上报的归档路径：仅接受服务端归档生成的 {@code yyyyMMdd/<jobNo>.pdf}。
     *
     * @param pdfPath 上报的相对路径（调用方保证非空）
     * @param jobNo   当前任务号（文件名必须与之对应）
     * @return 归一化后的相对路径（反斜杠统一为斜杠）
     * @throws ServiceException 路径不符合归档布局或任务号不匹配
     */
    public static String requireArchiveRelative(String pdfPath, String jobNo)
    {
        boolean valid = StringUtils.isNotEmpty(jobNo) && StringUtils.isNotEmpty(pdfPath);
        if (valid)
        {
            String normalized = pdfPath.replace('\\', '/');
            // 先做快速拒绝再正则：防止 ../ 混进日期段后仍匹配 [^/]+ 之外形态的变体
            valid = !normalized.contains("../") && !normalized.contains("/..") && !normalized.equals("..")
                    && !normalized.startsWith("/") && !normalized.contains(":")
                    && normalized.matches(ARCHIVE_LAYOUT_REGEX)
                    && normalized.endsWith("/" + jobNo + ".pdf");
        }
        if (!valid)
        {
            throw new ServiceException("上报的归档路径非法：仅接受服务端归档生成的相对路径（yyyyMMdd/任务号.pdf）");
        }
        return pdfPath.replace('\\', '/');
    }

    /**
     * 在 storage-path 内安全解析归档 PDF：normalize 后强制 startsWith(storagePath)
     * 且文件名以 .pdf 结尾；越界、绝对路径、非 PDF 一律拒绝。
     *
     * @param storagePath 归档根目录（bory.print.storage-path）
     * @param pdfPath     库中记录的相对路径（调用方保证非空）
     * @return 可读取的绝对路径
     * @throws ServiceException 路径非法或解析越界（消息不含路径原文）
     */
    public static Path resolveWithin(String storagePath, String pdfPath)
    {
        if (StringUtils.isEmpty(storagePath))
        {
            throw new ServiceException("打印归档存储目录未配置（bory.print.storage-path），已拒绝读取");
        }
        Path root;
        Path candidate;
        try
        {
            root = Paths.get(storagePath).toAbsolutePath().normalize();
            // resolve 传入绝对路径会整体替换 root，越界统一交给下方 startsWith 判定
            candidate = root.resolve(pdfPath).normalize();
        }
        catch (InvalidPathException | NullPointerException e)
        {
            throw new ServiceException("打印任务归档路径非法，已拒绝读取");
        }
        String fileName = candidate.getFileName() == null ? "" : candidate.getFileName().toString();
        if (!candidate.startsWith(root) || !fileName.toLowerCase().endsWith(".pdf"))
        {
            throw new ServiceException("打印任务归档路径非法，已拒绝读取");
        }
        return candidate;
    }
}
