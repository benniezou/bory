package com.bory.fms.asset.service.impl.support;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.bory.common.exception.ServiceException;

/**
 * 国标细类分类字典数据源（《資產分類層級字典》Excel 的 TSV 投影）
 * <p>
 * 文件：classpath:asset-category/national-category.tsv，共 510 行，覆盖 1~5 级。
 * 列：level、code、national_code、name、parent_code、years、residual_rate、annual_rate、policy_note。
 * 文件按 level 升序排列，父级必在子级之前，导入时顺序执行即可。
 * </p>
 * <p>
 * 折旧列口径：years 取「最低折旧年限(年)」；residual_rate 为小数（0.05），入库需乘 100
 * 转成百分数形式 5.0000；annual_rate 为小数（0.095 = 9.5%）。土地分支三行的值为「不计提」。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
public final class AssetCategoryNationalData
{
    /** 数据文件路径（相对 classpath） */
    private static final String RESOURCE = "asset-category/national-category.tsv";

    /** 表头行数 */
    private static final int HEADER_LINES = 1;

    /** 列数 */
    private static final int COLUMN_COUNT = 9;

    /** 年限列的特殊取值：不计提折旧 */
    public static final String NOT_DEPRECIATED = "不计提";

    private AssetCategoryNationalData()
    {
    }

    /** 一行分类字典数据 */
    public record Item(int level,
                       String code,
                       String nationalCode,
                       String name,
                       String parentCode,
                       String years,
                       String residualRate,
                       String annualRate,
                       String policyNote)
    {
        /** 是否写了折旧参数（1 级门类汇总行与「不计提」行返回 false） */
        public boolean hasDepreciation()
        {
            return years != null && !years.isEmpty() && !NOT_DEPRECIATED.equals(years);
        }
    }

    /**
     * 读取全部数据行
     *
     * @return 按文件中顺序排列的分类行
     */
    public static List<Item> load()
    {
        InputStream in = AssetCategoryNationalData.class.getClassLoader().getResourceAsStream(RESOURCE);
        if (in == null)
        {
            throw new ServiceException("国标分类数据文件缺失：" + RESOURCE);
        }
        List<Item> items = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
        {
            String line;
            int lineNo = 0;
            while ((line = reader.readLine()) != null)
            {
                lineNo++;
                if (lineNo <= HEADER_LINES || line.isBlank())
                {
                    continue;
                }
                String[] cells = line.split("\t", -1);
                if (cells.length < COLUMN_COUNT)
                {
                    throw new ServiceException("国标分类数据格式错误，第" + lineNo + "行列数不足");
                }
                items.add(new Item(
                        Integer.parseInt(cells[0].trim()),
                        cells[1].trim(),
                        emptyToNull(cells[2]),
                        cells[3].trim(),
                        emptyToNull(cells[4]),
                        emptyToNull(cells[5]),
                        emptyToNull(cells[6]),
                        emptyToNull(cells[7]),
                        emptyToNull(cells[8])));
            }
        }
        catch (IOException e)
        {
            throw new ServiceException("读取国标分类数据失败：" + e.getMessage());
        }
        return items;
    }

    private static String emptyToNull(String value)
    {
        String trimmed = value == null ? null : value.trim();
        return trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }
}
