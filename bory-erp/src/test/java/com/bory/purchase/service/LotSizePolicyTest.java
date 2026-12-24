package com.bory.purchase.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * MOQ/MPQ 圆整规则（M-02）。
 * <p>
 * 文档要求"MRP 建议量按 MOQ/MPQ 取整"，但取整真正发生的时点是选商之后：MOQ 与倍数挂在
 * {@code supplier_material}/{@code supplier_capability} 上，同一物料换个供应商结果就不同。
 * 本用例钉住的是这条规则本身的边界与唯一实现位置，防止它被复制成第二套口径。
 * </p>
 *
 * @author bory
 * @date 2026-12-23
 */
class LotSizePolicyTest
{
    @Test
    void floorAppliedBeforeMultipleRounding()
    {
        // demand=7、moq=10、multiple=5：先抬到 10，10 已是 5 的倍数 → 10（写成 5 或 15 都是顺序颠倒）
        assertEquals("10.000000", text(LotSizePolicy.round(bd("7"), bd("10"), bd("5"))));
        // demand=11 已过 MOQ → 按倍数上取整到 15
        assertEquals("15.000000", text(LotSizePolicy.round(bd("11"), bd("10"), bd("5"))));
        // 恰好等于倍数整数倍时不得再加一档
        assertEquals("10.000000", text(LotSizePolicy.round(bd("10"), bd("10"), bd("5"))));
    }

    @Test
    void absentLimitsLeaveDemandAlone()
    {
        assertEquals("7.000000", text(LotSizePolicy.round(bd("7"), null, null)));
        // 倍数 0 / 负数是脏数据，按"不做倍数取整"处理而不是抛 ArithmeticException
        assertEquals("8.000000", text(LotSizePolicy.round(bd("3"), bd("8"), bd("0"))));
        assertEquals("3.000000", text(LotSizePolicy.round(bd("3"), bd("0"), bd("-2"))));
        assertEquals("0.000000", text(LotSizePolicy.round(null, null, bd("5"))));
    }

    @Test
    void fractionalMultipleRoundsUpInSixDecimals()
    {
        assertEquals("7.500000", text(LotSizePolicy.round(bd("6"), null, bd("2.5"))));
        assertEquals("1.234568", text(LotSizePolicy.round(bd("1.2345678"), null, null)));
    }

    @Test
    void largeValuesDoNotOverflowScale()
    {
        // 数量列是 decimal(18,6)~decimal(20,6)，取整过程不得引入超长标度
        BigDecimal out = LotSizePolicy.round(bd("999999999.999999"), bd("1000000000"), bd("3"));
        assertEquals(6, out.scale());
        assertTrue(out.compareTo(bd("1000000000")) >= 0, out.toPlainString());
    }

    /** 规则只能有一处实现：选商服务里不得再留一份私有圆整方法。 */
    @Test
    void sourcingServiceDelegatesInsteadOfReimplementing() throws IOException
    {
        List<String> files = List.of(
                "bory-erp/src/main/java/com/bory/purchase/service/impl/PurchaseSourcingServiceImpl.java");
        Path repo = repoRoot();
        int delegated = 0;
        for (String rel : files)
        {
            String src = Files.readString(repo.resolve(rel));
            assertFalse(src.contains("private BigDecimal roundOrderQty"),
                    rel + " 又长出一份圆整实现，规则须收敛到 LotSizePolicy");
            assertTrue(src.contains("LotSizePolicy.round("), rel + " 未接规则");
            delegated++;
        }
        assertEquals(files.size(), delegated, "采集范围异常，本用例将空转通过");
    }

    private static BigDecimal bd(String value)
    {
        return new BigDecimal(value);
    }

    private static String text(BigDecimal value)
    {
        return value.toPlainString();
    }

    private Path repoRoot()
    {
        Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int i = 0; i < 4 && dir != null; i++, dir = dir.getParent())
        {
            if (Files.isDirectory(dir.resolve("bory-erp/src/main/java")))
            {
                return dir;
            }
        }
        throw new IllegalStateException("未找到仓库根目录（自 " + System.getProperty("user.dir") + " 向上找）");
    }
}
