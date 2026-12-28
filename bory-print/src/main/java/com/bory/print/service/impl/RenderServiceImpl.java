package com.bory.print.service.impl;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.print.config.RenderProperties;
import com.bory.print.domain.Job;
import com.bory.print.domain.Template;
import com.bory.print.mapper.JobMapper;
import com.bory.print.service.IRenderService;
import com.bory.print.service.ITemplateService;
import com.bory.print.util.ArchivePaths;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.openhtmltopdf.extend.FSSupplier;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import tools.jackson.databind.json.JsonMapper;

/**
 * 打印渲染 服务实现
 *
 * <p>渲染契约与前端设计器（bory-ui 的 PrintDesigner/html.ts）严格一致：
 * 绝对定位 mm 片段、{{fieldKey}} 占位、&lt;div class="print-qr" data-content="..."&gt;
 * 与 &lt;div class="print-logo"&gt; 占位。占位替换只做一遍原文扫描，业务数据里即使
 * 写着 {{xxx}} 也不会被二次替换（与既有字体/LOGO 模板惯例一致）。</p>
 *
 * <p>明细循环表分页：行高按字号/列宽/字数估算，表格盒装不下的行流入下一页，
 * 每页复用整套版式（表格自己的表头行随页重复），多页 PDF 由 PDFBox 合并。</p>
 *
 * @author bory
 */
@Service
public class RenderServiceImpl implements IRenderService
{
    private static final Logger log = LoggerFactory.getLogger(RenderServiceImpl.class);

    /** 与设计器一致：仅 word 字符作为占位 key */
    /** 标量字段：{{key}} 或 {{key|缺值文案}}（缺值文案由生成器转义后随模板持久化） */
    private static final Pattern TOKEN = Pattern.compile("\\{\\{(\\w+)(?:\\|([^}]*))?\\}\\}");

    /** 设计器输出的二维码占位（属性顺序固定由生成器保证） */
    private static final Pattern QR_MARKER = Pattern.compile(
            "<div class=\"print-qr\" data-content=\"([^\"]*)\" style=\"([^\"]*)\"></div>");

    /** 设计器输出的 LOGO 占位 */
    private static final Pattern LOGO_MARKER = Pattern.compile(
            "<div class=\"print-logo\" style=\"([^\"]*)\"></div>");

    /** 设计器输出的明细循环表占位：data-loop 为参数快照中的数组键（约定 items） */
    private static final Pattern LOOP_TABLE_MARKER = Pattern.compile(
            "<div class=\"print-table-loop\" data-loop=\"(\\w+)\" style=\"([^\"]*)\">(.*?)</div>", Pattern.DOTALL);

    /** 循环展开用：拆 table / 行（行可带属性，如汇总行的 class） */
    private static final Pattern TABLE_PART = Pattern.compile("<table([^>]*)>(.*?)</table>", Pattern.DOTALL);
    private static final Pattern TABLE_ROW = Pattern.compile("<tr[^>]*>.*?</tr>", Pattern.DOTALL);
    /** 汇总行：仅追加在循环表最后一页的数据行之后（合计紧跟末行） */
    private static final String SUMMARY_ROW_CLASS = "print-summary-row";

    /** 循环行内的明细字段占位（与整体 {{key}} 语法区分：点号不在 \w 内，单遍替换不会误伤） */
    private static final Pattern ITEM_TOKEN = Pattern.compile("\\{\\{item\\.(\\w+)\\}\\}");

    /** 探针标记：行首格内不可见 span，渲染后按基线差量出真实行高 */
    private static final Pattern FIRST_CELL_OPEN = Pattern.compile("<t[dh][^>]*>");
    private static final Pattern MARKER_TOKEN = Pattern.compile("PRHR|PRENDR|PR\\d+R");
    private static final Pattern VERTICAL_ALIGN = Pattern.compile("vertical-align\\s*:[^;\"']*");
    private static final String MARKER_STYLE = "font-size:1pt;color:#ffffff;";

    /** 探针页硬上限（mm）与每行预留（mm）：实测行高最大 ~48mm；触顶跨页会使基线坐标回绕，按块拆分 */
    private static final double PROBE_PAGE_MAX_MM = 5000;
    private static final double PROBE_ROW_MM = 55;

    /** 页级伪字段：{{pageNo}}/{{pageCount}} 不参与参数快照替换，逐页代入；允许带 |缺省 写法（落纸恒为真实页码） */
    private static final Pattern PAGE_TOKEN = Pattern.compile("\\{\\{(pageNo|pageCount)(?:\\|[^}]*)?\\}\\}");
    private static final String LAST_PAGE_ONLY_CLASS = "print-last-page-only";

    /** 二维码位图边长（px）：按 mm 盒缩放显示，512 足够 300dpi 内可扫 */
    private static final int QR_PX = 512;

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private JobMapper printJobMapper;

    @Autowired
    private ITemplateService printTemplateService;

    @Autowired
    private RenderProperties properties;

    @Override
    public Job renderJob(Long id, String operator)
    {
        Job job = requireJob(id);
        String existingRelative = StringUtils.isNotEmpty(job.getPdfPath()) ? job.getPdfPath() : archiveRelative(job);
        Path existing = ArchivePaths.resolveWithin(properties.getStoragePath(), existingRelative);
        if (Files.isRegularFile(existing))
        {
            byte[] archived = readArchive(job, existing);
            verifyArchiveSha(job, archived);
            if (StringUtils.isEmpty(job.getPdfPath()))
            {
                fillArchive(job, existingRelative, sha256(archived), operator);
            }
            return job;
        }
        byte[] pdf = renderToBytes(job);
        String relativePath = archive(job, pdf);
        fillArchive(job, relativePath, sha256(pdf), operator);
        return job;
    }

    @Override
    public byte[] loadPdf(Long id, String operator)
    {
        Job job = requireJob(id);
        if (StringUtils.isNotEmpty(job.getPdfPath()))
        {
            // 路径穿越守卫（BORY-12-0324）：normalize 后强制仍在 storage-path 内且为 .pdf，
            // 非法路径直接拒绝，不回退渲染也不外显路径原文
            Path archived = ArchivePaths.resolveWithin(properties.getStoragePath(), job.getPdfPath());
            if (Files.isRegularFile(archived))
            {
                byte[] bytes = readArchive(job, archived);
                verifyArchiveSha(job, bytes);
                return bytes;
            }
        }
        byte[] pdf = renderToBytes(job);
        String relativePath = archive(job, pdf);
        fillArchive(job, relativePath, sha256(pdf), operator);
        return pdf;
    }

    private byte[] readArchive(Job job, Path archived)
    {
        try
        {
            return Files.readAllBytes(archived);
        }
        catch (Exception e)
        {
            // 底层 IOException 消息含服务器绝对路径，只落日志不外显（BORY-12-0324）
            log.warn("归档 PDF 读取失败 jobId={}", job.getId(), e);
            throw new ServiceException("归档 PDF 读取失败，请重新生成渲染");
        }
    }

    private void verifyArchiveSha(Job job, byte[] bytes)
    {
        if (StringUtils.isNotEmpty(job.getPdfSha256()) && !job.getPdfSha256().equalsIgnoreCase(sha256(bytes)))
        {
            log.warn("归档 PDF 完整性校验失败 jobId={}", job.getId());
            throw new ServiceException("归档 PDF 完整性校验失败，请重新生成渲染");
        }
    }

    private String archiveRelative(Job job)
    {
        Date basis = job.getGmtCreate() != null ? job.getGmtCreate() : new Date();
        return new SimpleDateFormat("yyyyMMdd").format(basis) + "/" + job.getJobNo() + ".pdf";
    }

    /**
     * 片段 → 完整页面 → PDF 字节
     */
    private byte[] renderToBytes(Job job)
    {
        Template template = printTemplateService.selectTemplateById(job.getTemplateId());
        if (template == null)
        {
            throw new ServiceException("打印模板不存在或已删除，无法渲染");
        }
        if ((job.getTemplateVersion() != null && !Objects.equals(template.getVersion(), job.getTemplateVersion()))
                || (StringUtils.isNotEmpty(job.getTemplateCode())
                        && !job.getTemplateCode().equals(template.getTemplateCode())))
        {
            throw new ServiceException("任务模板快照不一致，禁止渲染（任务 v" + job.getTemplateVersion()
                    + " / 当前模板 v" + template.getVersion() + "）");
        }
        if (Template.TYPE_DOCX.equals(Template.normalizeType(template.getTemplateType())))
        {
            throw new ServiceException("Word(DOCX) 模板渲染引擎尚未接入，无法渲染");
        }
        if (StringUtils.isEmpty(template.getHtmlContent()))
        {
            throw new ServiceException("模板「" + template.getTemplateCode() + "」未配置 HTML 片段，请先用设计器编排并保存草稿");
        }
        Map<String, Object> params = parseParams(job);
        String fragment = substituteTokens(template.getHtmlContent(), paramValues(job, params));
        List<String> pages = paginateLoopTables(fragment, params);
        List<String> framed = new ArrayList<>(pages.size());
        for (int i = 0; i < pages.size(); i++)
        {
            framed.add(finishPage(framePage(pages.get(i), i + 1, pages.size())));
        }
        if (framed.size() == 1)
        {
            return renderPdf(assembleDocument(template, framed.get(0)));
        }
        List<byte[]> rendered = new ArrayList<>(framed.size());
        for (String page : framed)
        {
            rendered.add(renderPdf(assembleDocument(template, page)));
        }
        return mergePdfs(rendered);
    }

    private String finishPage(String fragment)
    {
        return replaceLogoMarkers(replaceQrMarkers(fragment));
    }

    /**
     * 页级加工：{{pageNo}}/{{pageCount}} 按当前页代入；
     * class 含 print-last-page-only 的元素仅在最后一页保留（如合计块）
     */
    private String framePage(String fragment, int pageNo, int pageCount)
    {
        String page = fragment;
        if (pageNo < pageCount)
        {
            page = stripElementsWithClass(page, LAST_PAGE_ONLY_CLASS);
        }
        if (page.contains("{{pageNo") || page.contains("{{pageCount"))
        {
            Matcher matcher = PAGE_TOKEN.matcher(page);
            StringBuilder out = new StringBuilder(page.length());
            while (matcher.find())
            {
                matcher.appendReplacement(out, Matcher.quoteReplacement(
                        "pageNo".equals(matcher.group(1)) ? String.valueOf(pageNo) : String.valueOf(pageCount)));
            }
            matcher.appendTail(out);
            page = out.toString();
        }
        return page;
    }

    /**
     * 删除带指定 class 的整元素（按同名标签深度配对定位闭合，支持嵌套）；标签不配对时保留原文
     */
    private String stripElementsWithClass(String fragment, String className)
    {
        Pattern open = Pattern.compile("<([a-zA-Z][\\w-]*)\\b[^>]*class=\"[^\"]*\\b"
                + Pattern.quote(className) + "\\b[^\"]*\"[^>]*>");
        Matcher matcher = open.matcher(fragment);
        StringBuilder out = new StringBuilder(fragment.length());
        int cursor = 0;
        while (matcher.find(cursor))
        {
            int end = elementEnd(fragment, matcher.end(), matcher.group(1));
            if (end < 0)
            {
                break;
            }
            out.append(fragment, cursor, matcher.start());
            cursor = end;
        }
        out.append(fragment, cursor, fragment.length());
        return out.toString();
    }

    private int elementEnd(String fragment, int contentStart, String tag)
    {
        if (contentStart >= 2 && fragment.charAt(contentStart - 2) == '/')
        {
            return contentStart;
        }
        Pattern pattern = Pattern.compile("<(/?)" + Pattern.quote(tag) + "(?=[\\s/>])[^>]*?(/?)>",
                Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(fragment);
        matcher.region(contentStart, fragment.length());
        int depth = 1;
        while (matcher.find())
        {
            if (!matcher.group(1).isEmpty())
            {
                if (--depth == 0)
                {
                    return matcher.end();
                }
            }
            else if (matcher.group(2).isEmpty())
            {
                depth++;
            }
        }
        return -1;
    }

    /**
     * 参数快照：整体解析一次，标量走占位替换，数组走明细循环展开
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> parseParams(Job job)
    {
        if (StringUtils.isEmpty(job.getParamsJson()))
        {
            return Collections.emptyMap();
        }
        try
        {
            return JSON.readValue(job.getParamsJson(), Map.class);
        }
        catch (Exception e)
        {
            throw new ServiceException("任务渲染参数不是合法 JSON：" + e.getMessage());
        }
    }

    /**
     * 渲染取值：内置打印日期/打印人，业务参数快照覆盖同名 key；数组/对象不参与标量替换
     */
    private Map<String, String> paramValues(Job job, Map<String, Object> params)
    {
        Map<String, String> values = new LinkedHashMap<>();
        Date basis = job.getGmtCreate() != null ? job.getGmtCreate() : new Date();
        values.put("printDate", new SimpleDateFormat("yyyy-MM-dd").format(basis));
        values.put("printUser", StringUtils.trimToEmpty(job.getCreateBy()));
        for (Map.Entry<String, Object> entry : params.entrySet())
        {
            Object value = entry.getValue();
            if (value == null || value instanceof Collection || value instanceof Map)
            {
                continue;
            }
            values.put(entry.getKey(), String.valueOf(value));
        }
        return values;
    }

    /**
     * 明细循环表展开与分页：数据行按参数数组逐条克隆，{{item.key}} 代入行值；
     * 行高以探针页实测为准，表格盒装不下的行流入下一页，每页复用整套版式。
     * 多个循环表各自分页，页数取最大值，行数少的循环表后续页只留表头。
     */
    private List<String> paginateLoopTables(String fragment, Map<String, Object> params)
    {
        Matcher scan = LOOP_TABLE_MARKER.matcher(fragment);
        List<LoopTablePages> loops = new ArrayList<>();
        while (scan.find())
        {
            loops.add(buildLoopPages(scan.group(2), scan.group(3), params.get(scan.group(1))));
        }
        if (loops.isEmpty())
        {
            return List.of(fragment);
        }
        int pageCount = loops.stream().mapToInt(LoopTablePages::pageCount).max().orElse(1);
        List<String> pages = new ArrayList<>(pageCount);
        for (int page = 0; page < pageCount; page++)
        {
            Matcher matcher = LOOP_TABLE_MARKER.matcher(fragment);
            StringBuilder out = new StringBuilder(fragment.length());
            int loopIndex = 0;
            while (matcher.find())
            {
                LoopTablePages loop = loops.get(loopIndex++);
                String replacement = "<div style=\"" + loop.style + "\">" + loop.table(page) + "</div>";
                matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
            }
            matcher.appendTail(out);
            pages.add(out.toString());
        }
        return pages;
    }

    /** 单个循环表的逐页表格：表头行固定，数据行按行高估算切页，汇总行仅末页追加 */
    private static final class LoopTablePages
    {
        private String style = "";
        private String tableAttr = "";
        private String headerRows = "";
        private String summaryRows = "";
        private final List<List<String>> bodies = new ArrayList<>();

        int pageCount()
        {
            return bodies.size();
        }

        String table(int page)
        {
            StringBuilder body = new StringBuilder();
            if (page < bodies.size())
            {
                for (String row : bodies.get(page))
                {
                    body.append(row);
                }
            }
            String tail = page == bodies.size() - 1 ? summaryRows : "";
            return "<table" + tableAttr + ">" + headerRows + body + tail + "</table>";
        }
    }

    private LoopTablePages buildLoopPages(String style, String tableHtml, Object source)
    {
        LoopTablePages loop = new LoopTablePages();
        loop.style = style;
        List<?> items = source instanceof List<?> list ? list : Collections.emptyList();
        Matcher table = TABLE_PART.matcher(tableHtml);
        if (!table.find())
        {
            loop.bodies.add(Collections.emptyList());
            return loop;
        }
        loop.tableAttr = table.group(1);
        Matcher rows = TABLE_ROW.matcher(table.group(2));
        List<String> bodyTemplates = new ArrayList<>();
        List<String> summaryRows = new ArrayList<>();
        StringBuilder header = new StringBuilder();
        while (rows.find())
        {
            String row = rows.group();
            if (row.contains(SUMMARY_ROW_CLASS))
            {
                summaryRows.add(row);
            }
            else if (row.contains("<th"))
            {
                header.append(row);
            }
            else
            {
                bodyTemplates.add(row);
            }
        }
        loop.headerRows = header.toString();
        loop.summaryRows = String.join("", summaryRows);
        if (items.isEmpty())
        {
            loop.bodies.add(Collections.emptyList());
            return loop;
        }
        List<String> expanded = new ArrayList<>(items.size());
        for (Object item : items)
        {
            StringBuilder row = new StringBuilder();
            for (String template : bodyTemplates)
            {
                row.append(substituteItemTokens(template, item instanceof Map<?, ?> map ? map : Collections.emptyMap()));
            }
            expanded.add(row.toString());
        }
        // 探针实测行高切片：openhtmltopdf 会把超出表格盒的行整体丢弃（不是裁切显示），
        // 估算偏差即丢数据，行高必须以实际渲染为准
        double boxWidth = styleMm(style, "width", 180);
        double[] heights = measureRowHeights(loop.tableAttr, loop.headerRows, expanded, boxWidth);
        double usable = Math.max(styleMm(style, "height", 100) - 2.0, 10);
        List<String> current = new ArrayList<>();
        List<Double> pageUsed = new ArrayList<>();
        List<int[]> ranges = new ArrayList<>();
        double used = heights[0];
        int pageFrom = 0;
        for (int i = 0; i < expanded.size(); i++)
        {
            double height = heights[i + 1];
            if (!current.isEmpty() && used + height > usable)
            {
                loop.bodies.add(current);
                pageUsed.add(used);
                ranges.add(new int[] { pageFrom, i });
                current = new ArrayList<>();
                used = heights[0];
                pageFrom = i;
            }
            current.add(expanded.get(i));
            used += height;
        }
        if (!current.isEmpty() || loop.bodies.isEmpty())
        {
            loop.bodies.add(current);
            pageUsed.add(used);
            ranges.add(new int[] { pageFrom, expanded.size() });
        }
        // 汇总行只随末页出现，必须预留其高度：末页放不下时把尾部数据行顺延到新页
        if (!summaryRows.isEmpty())
        {
            double[] summaryHeights = measureRowHeights(loop.tableAttr, null, summaryRows, boxWidth);
            double summaryHeight = 0;
            for (int i = 0; i < summaryRows.size(); i++)
            {
                summaryHeight += summaryHeights[i + 1];
            }
            while (summaryHeight > 0)
            {
                int lastPage = loop.bodies.size() - 1;
                List<String> last = loop.bodies.get(lastPage);
                // 末页只剩单行仍放不下汇总时停手：宁可汇总被盒高裁剪，也保证数据行不丢、不产生空页
                if (pageUsed.get(lastPage) + summaryHeight <= usable || last.size() <= 1)
                {
                    break;
                }
                int movedIdx = ranges.get(lastPage)[1] - 1;
                last.remove(last.size() - 1);
                ranges.get(lastPage)[1] = movedIdx;
                pageUsed.set(lastPage, pageUsed.get(lastPage) - heights[movedIdx + 1]);
                List<String> fresh = new ArrayList<>();
                fresh.add(expanded.get(movedIdx));
                loop.bodies.add(fresh);
                ranges.add(new int[] { movedIdx, movedIdx + 1 });
                pageUsed.add(heights[0] + heights[movedIdx + 1]);
            }
        }
        return loop;
    }

    /**
     * 行高实测：把表格以自然高度渲染到一张超长探针页，每行首格插入 1pt 白色标记，
     * 用标记首行基线差分行高（探针行统一顶对齐后，首行基线偏移为常量相互抵消）。
     * 返回 [表头高, 行1高, ..., 行n高]（mm）；超过单页上限的行数按块拆分，每块独立探针页。
     */
    private double[] measureRowHeights(String tableAttr, String headerRows, List<String> rows, double boxWidth)
    {
        int chunkSize = (int) ((PROBE_PAGE_MAX_MM - 80) / PROBE_ROW_MM);
        double[] heights = new double[rows.size() + 1];
        for (int start = 0; start < rows.size(); start += chunkSize)
        {
            int end = Math.min(start + chunkSize, rows.size());
            Map<String, Float> baselines = probeBaselines(tableAttr, start == 0 ? headerRows : null,
                    rows.subList(start, end), boxWidth);
            if (start == 0)
            {
                heights[0] = baselineGapMm(baselines, "PRHR", "PR0R", 8.0);
            }
            for (int i = start; i < end; i++)
            {
                String from = "PR" + (i - start) + "R";
                String to = i + 1 < end ? "PR" + (i - start + 1) + "R" : "PRENDR";
                heights[i + 1] = baselineGapMm(baselines, from, to, 15.0);
            }
        }
        return heights;
    }

    /**
     * 单页探针：把若干行渲染到一张超长页，返回行首标记的基线（pt，自上而下递增）
     */
    private Map<String, Float> probeBaselines(String tableAttr, String headerRows, List<String> rows, double boxWidth)
    {
        StringBuilder probeRows = new StringBuilder();
        if (headerRows != null)
        {
            probeRows.append(markerize(headerRows, "PRHR"));
        }
        for (int i = 0; i < rows.size(); i++)
        {
            probeRows.append(markerize(rows.get(i), "PR" + i + "R"));
        }
        probeRows.append("<tr><td style=\"border:0.2mm solid #ffffff;padding:1mm;font-size:10pt;color:#ffffff;\">PRENDR</td></tr>");
        double probeHeight = Math.min(80 + rows.size() * PROBE_ROW_MM, PROBE_PAGE_MAX_MM);
        String family = StringUtils.trimToEmpty(properties.getFontFamily()).replace("\"", "");
        String probe = "<!DOCTYPE html><html><head><meta charset=\"utf-8\"/><style>"
                + "@page { size: " + formatDouble(boxWidth) + "mm " + formatDouble(probeHeight) + "mm; margin: 0; }"
                + "html, body { margin: 0; padding: 0; }"
                + "body { font-family: \"" + family + "\", \"SimSun\", \"Songti SC\", serif; }"
                + "</style></head><body><div style=\"width:" + formatDouble(boxWidth) + "mm;\">"
                + "<table" + tableAttr + ">" + probeRows + "</table></div></body></html>";
        return markerBaselines(renderPdf(probe));
    }

    private String markerize(String rowHtml, String key)
    {
        // 探针行统一顶对齐：行高由最高单元格决定，与对齐方式无关；
        // 而 middle/bottom 会让标记基线落在行中部/底部，基线差变成相邻行高的均值而非单行行高
        String topAligned = VERTICAL_ALIGN.matcher(rowHtml).replaceAll("vertical-align:top");
        Matcher cell = FIRST_CELL_OPEN.matcher(topAligned);
        if (!cell.find())
        {
            return topAligned;
        }
        return topAligned.substring(0, cell.end())
                + "<span style=\"" + MARKER_STYLE + "\">" + key + "</span>"
                + topAligned.substring(cell.end());
    }

    private Map<String, Float> markerBaselines(byte[] pdf)
    {
        try (PDDocument doc = PDDocument.load(pdf))
        {
            Map<String, Float> baselines = new HashMap<>();
            PDFTextStripper stripper = new PDFTextStripper()
            {
                @Override
                protected void writeString(String text, List<TextPosition> positions) throws IOException
                {
                    Matcher matcher = MARKER_TOKEN.matcher(text);
                    while (matcher.find())
                    {
                        baselines.putIfAbsent(matcher.group(), positions.isEmpty() ? 0f : positions.get(0).getY());
                    }
                    super.writeString(text, positions);
                }
            };
            stripper.setSortByPosition(true);
            stripper.getText(doc);
            return baselines;
        }
        catch (Exception e)
        {
            throw new ServiceException("明细行高测量失败：" + e.getMessage());
        }
    }

    /**
     * 上下相邻两个标记首行基线之差（mm）；提取坐标自上而下递增，故取 to-from。
     * 探针行已统一顶对齐，首行基线相对行顶的偏移为常量，差值即上一行的行高。
     */
    private double baselineGapMm(Map<String, Float> baselines, String from, String to, double fallbackMm)
    {
        Float a = baselines.get(from);
        Float b = baselines.get(to);
        if (a == null || b == null)
        {
            return fallbackMm;
        }
        double gapMm = (b - a) * 25.4 / 72.0;
        return gapMm > 0.5 ? gapMm : fallbackMm;
    }

    private static String formatDouble(double value)
    {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private static double styleMm(String style, String prop, double fallback)
    {
        Matcher matcher = Pattern.compile(prop + ":([\\d.]+)mm").matcher(style);
        return matcher.find() ? Double.parseDouble(matcher.group(1)) : fallback;
    }

    private String substituteItemTokens(String template, Map<?, ?> item)
    {
        if (template.isEmpty())
        {
            return template;
        }
        Matcher matcher = ITEM_TOKEN.matcher(template);
        StringBuilder out = new StringBuilder(template.length());
        while (matcher.find())
        {
            Object value = item.get(matcher.group(1));
            matcher.appendReplacement(out, Matcher.quoteReplacement(
                    HtmlUtils.htmlEscape(value == null ? "" : String.valueOf(value))));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    /**
     * {{key}} 单遍替换：未知 key 用 `|` 后的缺值文案，仍无则置空，代入值 XML 转义，不参与二次扫描；
     * {{pageNo}}/{{pageCount}} 是逐页伪字段，保留待 framePage 代入
     */
    private String substituteTokens(String fragment, Map<String, String> values)
    {
        Matcher matcher = TOKEN.matcher(fragment);
        StringBuilder out = new StringBuilder(fragment.length());
        while (matcher.find())
        {
            String key = matcher.group(1);
            if ("pageNo".equals(key) || "pageCount".equals(key))
            {
                matcher.appendReplacement(out, Matcher.quoteReplacement(matcher.group()));
                continue;
            }
            String value = values.getOrDefault(key, "");
            if (value.isEmpty() && matcher.group(2) != null)
            {
                matcher.appendReplacement(out, Matcher.quoteReplacement(matcher.group(2)));
                continue;
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(HtmlUtils.htmlEscape(value)));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    /**
     * print-qr 占位 → 二维码图片（保留原 mm 定位盒）
     */
    private String replaceQrMarkers(String fragment)
    {
        Matcher matcher = QR_MARKER.matcher(fragment);
        StringBuilder out = new StringBuilder(fragment.length());
        while (matcher.find())
        {
            String content = HtmlUtils.htmlUnescape(matcher.group(1)).trim();
            if (content.isEmpty())
            {
                throw new ServiceException("模板二维码未绑定字段或绑定字段无数据，无法生成二维码");
            }
            String img = "<img src=\"" + qrDataUri(content) + "\" style=\"" + matcher.group(2) + "\"/>";
            matcher.appendReplacement(out, Matcher.quoteReplacement(img));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    /**
     * print-logo 占位 → 配置的 LOGO 图片；未配置则清空占位
     */
    private String replaceLogoMarkers(String fragment)
    {
        Matcher matcher = LOGO_MARKER.matcher(fragment);
        StringBuilder out = new StringBuilder(fragment.length());
        while (matcher.find())
        {
            String img = StringUtils.isEmpty(properties.getLogoPath())
                    ? ""
                    : "<img src=\"" + logoDataUri() + "\" style=\"" + matcher.group(1) + "\"/>";
            matcher.appendReplacement(out, Matcher.quoteReplacement(img));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    /**
     * 完整文档：@page 尺寸取模板 mm 值，页边距归零（画布坐标即页面坐标）
     */
    private String assembleDocument(Template template, String fragment)
    {
        String width = formatMm(template.getWidthMm(), new BigDecimal("210"));
        String height = formatMm(template.getHeightMm(), new BigDecimal("297"));
        String family = StringUtils.trimToEmpty(properties.getFontFamily()).replace("\"", "");
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\"/><style>"
                + "@page { size: " + width + "mm " + height + "mm; margin: 0; }"
                + "html, body { margin: 0; padding: 0; }"
                + "body { font-family: \"" + family + "\", \"SimSun\", \"Songti SC\", serif; }"
                + "img { border: 0; }"
                + "</style></head><body>" + fragment + "</body></html>";
    }

    private String formatMm(BigDecimal value, BigDecimal fallback)
    {
        BigDecimal mm = value != null && value.signum() > 0 ? value : fallback;
        return mm.stripTrailingZeros().toPlainString();
    }

    /**
     * openhtmltopdf 渲染：字体以 supplier 注册多个别名（设计器片段声明 SimSun/Songti SC）
     */
    private byte[] renderPdf(String html)
    {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream())
        {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.useFont(fontSupplier(), StringUtils.trimToEmpty(properties.getFontFamily()));
            builder.useFont(fontSupplier(), "SimSun");
            builder.useFont(fontSupplier(), "Songti SC");
            builder.withHtmlContent(html, null);
            builder.toStream(out);
            builder.run();
            return out.toByteArray();
        }
        catch (ServiceException e)
        {
            throw e;
        }
        catch (Exception e)
        {
            throw new ServiceException("PDF 渲染失败：" + e.getMessage());
        }
    }

    private FSSupplier<InputStream> fontSupplier()
    {
        return () -> openResource(properties.getFontPath(), "中文字体", "bory.print.font-path");
    }

    /**
     * 多页合并：每页单独渲染后按序拼接（PDFBox 内存合并）
     */
    private byte[] mergePdfs(List<byte[]> pages)
    {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream())
        {
            PDFMergerUtility merger = new PDFMergerUtility();
            merger.setDestinationStream(out);
            for (byte[] page : pages)
            {
                merger.addSource(new ByteArrayInputStream(page));
            }
            merger.mergeDocuments(MemoryUsageSetting.setupMainMemoryOnly());
            return out.toByteArray();
        }
        catch (Exception e)
        {
            throw new ServiceException("多页 PDF 合并失败：" + e.getMessage());
        }
    }

    /**
     * classpath: 前缀或操作系统绝对路径；缺失时报出可执行的配置提示
     */
    private InputStream openResource(String path, String label, String configKey)
    {
        if (StringUtils.isEmpty(path))
        {
            throw new ServiceException("未配置" + label + "，请在 application.yml 设置 " + configKey);
        }
        try
        {
            if (path.startsWith("classpath:"))
            {
                return new ClassPathResource(path.substring("classpath:".length())).getInputStream();
            }
            return Files.newInputStream(Paths.get(path));
        }
        catch (Exception e)
        {
            throw new ServiceException(label + "文件不存在或不可读：" + path + "（配置项 " + configKey + "）");
        }
    }

    /**
     * 二维码 PNG data URI（UTF-8 编码，纠错等级 M）
     */
    private String qrDataUri(String content)
    {
        try
        {
            Map<EncodeHintType, Object> hints = new HashMap<>();
            hints.put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name());
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 0);
            com.google.zxing.common.BitMatrix matrix = new QRCodeWriter()
                    .encode(content, BarcodeFormat.QR_CODE, QR_PX, QR_PX, hints);
            BufferedImage image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);
            for (int x = 0; x < matrix.getWidth(); x++)
            {
                for (int y = 0; y < matrix.getHeight(); y++)
                {
                    image.setRGB(x, y, matrix.get(x, y) ? 0x000000 : 0xFFFFFF);
                }
            }
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(image, "png", png);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(png.toByteArray());
        }
        catch (Exception e)
        {
            throw new ServiceException("二维码生成失败：" + e.getMessage());
        }
    }

    /**
     * LOGO 以原格式内嵌为 data URI（仅 PNG/JPEG）
     */
    private String logoDataUri()
    {
        String path = properties.getLogoPath();
        String lower = path.toLowerCase();
        String mime;
        if (lower.endsWith(".png"))
        {
            mime = "image/png";
        }
        else if (lower.endsWith(".jpg") || lower.endsWith(".jpeg"))
        {
            mime = "image/jpeg";
        }
        else
        {
            throw new ServiceException("LOGO 仅支持 PNG/JPEG 图片：" + path);
        }
        try (InputStream in = openResource(path, "LOGO", "bory.print.logo-path"))
        {
            return "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(in.readAllBytes());
        }
        catch (ServiceException e)
        {
            throw e;
        }
        catch (Exception e)
        {
            throw new ServiceException("LOGO 读取失败：" + e.getMessage());
        }
    }

    /**
     * 归档到 storage/yyyyMMdd/任务号.pdf，返回相对路径；临时文件落同目录保证原子改名
     */
    private String archive(Job job, byte[] pdf)
    {
        Path tmp = null;
        try
        {
            Date basis = job.getGmtCreate() != null ? job.getGmtCreate() : new Date();
            String day = new SimpleDateFormat("yyyyMMdd").format(basis);
            Path dir = Paths.get(properties.getStoragePath()).resolve(day);
            Files.createDirectories(dir);
            Path target = dir.resolve(job.getJobNo() + ".pdf");
            if (Files.exists(target))
            {
                throw new ServiceException("归档 PDF 已存在，拒绝覆盖历史文件");
            }
            tmp = Files.createTempFile(dir, job.getJobNo(), ".tmp");
            Files.write(tmp, pdf);
            Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE);
            return day + "/" + job.getJobNo() + ".pdf";
        }
        catch (ServiceException e)
        {
            throw e;
        }
        catch (Exception e)
        {
            // 磁盘异常消息含归档绝对路径，只落日志不外显（BORY-12-0324）
            log.warn("PDF 归档失败 jobId={}", job.getId(), e);
            throw new ServiceException("PDF 归档失败，请稍后重试");
        }
        finally
        {
            if (tmp != null)
            {
                try
                {
                    Files.deleteIfExists(tmp);
                }
                catch (Exception e)
                {
                    log.warn("PDF 归档临时文件清理失败 jobId={}", job.getId(), e);
                }
            }
        }
    }

    /**
     * 回填归档信息：pdfPath 存相对路径（跟随 storage-path 迁移），sha256 便于对账
     */
    private void fillArchive(Job job, String relativePath, String sha256, String operator)
    {
        Job patch = new Job();
        patch.setId(job.getId());
        patch.setPdfPath(relativePath);
        patch.setPdfSha256(sha256);
        patch.setUpdateBy(StringUtils.isEmpty(operator) ? "system" : operator);
        patch.setGmtModified(new Date());
        printJobMapper.updateById(patch);
        job.setPdfPath(relativePath);
        job.setPdfSha256(sha256);
    }

    private String sha256(byte[] bytes)
    {
        try
        {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest)
            {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        }
        catch (Exception e)
        {
            throw new ServiceException("SHA-256 计算失败：" + e.getMessage());
        }
    }

    private Job requireJob(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("打印任务ID不能为空");
        }
        Job job = printJobMapper.selectById(id);
        if (job == null)
        {
            throw new ServiceException("打印任务不存在或已删除");
        }
        return job;
    }
}
