package com.bory.common.utils.poi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.poi.ss.usermodel.Name;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * B-04 验收：隐藏下拉工作表名解析不再因无前缀/带引号/畸形公式越界或重复建表。
 */
class ExcelUtilHiddenValidationTest
{
    private static ExcelUtil<Object> utilWith(XSSFWorkbook wb) throws Exception
    {
        ExcelUtil<Object> util = new ExcelUtil<>(Object.class);
        Field f = ExcelUtil.class.getDeclaredField("wb");
        f.setAccessible(true);
        f.set(util, wb);
        return util;
    }

    private static void overwriteFormula(Name name, String formula) throws Exception
    {
        Field ctField = name.getClass().getDeclaredField("_ctName");
        ctField.setAccessible(true);
        Object ct = ctField.get(name);
        Method setStringValue = ct.getClass().getMethod("setStringValue", String.class);
        setStringValue.invoke(ct, formula);
    }

    private static void assertNoNameDuplicates(XSSFWorkbook wb, String name)
    {
        assertEquals(1, wb.getAllNames().stream().filter(n -> name.equals(n.getNameName())).count());
    }

    @Test
    @DisplayName("B04-TC-00 静态守卫：不再直接按 indexOf('!') 截取")
    void staticGuardUsesSafeExtractor() throws Exception
    {
        String source = Files.readString(Path.of(
                "src/main/java/com/bory/common/utils/poi/ExcelUtil.java"));
        assertFalse(source.contains("refersToFormula.substring(0, refersToFormula.indexOf(\"!\"))"));
        assertTrue(source.contains("extractSheetNameFromFormula(refersToFormula)"));
    }

    @Test
    @DisplayName("B04-TC-01 公式解析矩阵：任意输入不抛异常且解析正确")
    void extractSheetNameFromFormulaMatrix()
    {
        assertEquals("combo_0_0", ExcelUtil.extractSheetNameFromFormula("combo_0_0!$A$1:$A$5"));
        assertEquals("combo 0_0", ExcelUtil.extractSheetNameFromFormula("'combo 0_0'!$A$1:$A$5"));
        assertEquals("it's", ExcelUtil.extractSheetNameFromFormula("'it''s'!$A$1"));
        assertNull(ExcelUtil.extractSheetNameFromFormula("!$A$1"));
        assertNull(ExcelUtil.extractSheetNameFromFormula("$A$1:$A$5"));
        assertEquals("combo_0_0", ExcelUtil.extractSheetNameFromFormula("=combo_0_0!$A$1:$A$5"));
        assertNull(ExcelUtil.extractSheetNameFromFormula("''"));
        assertNull(ExcelUtil.extractSheetNameFromFormula(null));
        assertNull(ExcelUtil.extractSheetNameFromFormula(""));
        assertEquals("combo_0_0", ExcelUtil.extractSheetNameFromFormula("  combo_0_0 ! $A$1"));
    }

    @Test
    @DisplayName("B04-TC-02 首次创建隐藏下拉：隐藏表、名称与校验引用正确")
    void firstHiddenValidationCreatesSheetAndName() throws Exception
    {
        XSSFWorkbook wb = new XSSFWorkbook();
        Sheet sheet = wb.createSheet("target");
        ExcelUtil<Object> util = utilWith(wb);

        util.setXSSFValidationWithHidden(sheet, new String[] { "A", "B", "C" }, "请选择", 1, 10, 0, 0);

        assertEquals(2, wb.getNumberOfSheets());
        Sheet hidden = wb.getSheet("combo_0_0");
        assertNotNull(hidden);
        assertTrue(wb.isSheetHidden(wb.getSheetIndex(hidden)));
        assertEquals("A", hidden.getRow(0).getCell(0).getStringCellValue());
        assertEquals("C", hidden.getRow(2).getCell(0).getStringCellValue());
        Name name = wb.getName("combo_0_0_data");
        assertNotNull(name);
        assertEquals("combo_0_0!$A$1:$A$3", name.getRefersToFormula());
        assertEquals(1, sheet.getDataValidations().size());
        assertNoNameDuplicates(wb, "combo_0_0_data");
    }

    @Test
    @DisplayName("B04-TC-03 重复调用：隐藏表不重复创建，下拉仍生效")
    void repeatedCallDoesNotDuplicateHiddenSheet() throws Exception
    {
        XSSFWorkbook wb = new XSSFWorkbook();
        Sheet sheet = wb.createSheet("target");
        ExcelUtil<Object> util = utilWith(wb);

        util.setXSSFValidationWithHidden(sheet, new String[] { "A", "B" }, null, 1, 10, 0, 0);
        util.setXSSFValidationWithHidden(sheet, new String[] { "A", "B" }, null, 1, 10, 0, 0);

        assertEquals(2, wb.getNumberOfSheets());
        assertNotNull(wb.getSheet("combo_0_0"));
        assertNoNameDuplicates(wb, "combo_0_0_data");
        assertEquals(2, sheet.getDataValidations().size());
    }

    @Test
    @DisplayName("B04-TC-04 名称引用为带引号工作表名：命中既有隐藏表不重复建表")
    void quotedFormulaResolvesExistingHiddenSheet() throws Exception
    {
        XSSFWorkbook wb = new XSSFWorkbook();
        Sheet target = wb.createSheet("target");
        Sheet hidden = wb.createSheet("combo_0_0");
        hidden.createRow(0).createCell(0).setCellValue("A");
        hidden.createRow(1).createCell(0).setCellValue("B");
        Name name = wb.createName();
        name.setNameName("combo_0_0_data");
        name.setRefersToFormula("'combo_0_0'!$A$1:$A$2");
        ExcelUtil<Object> util = utilWith(wb);

        util.setXSSFValidationWithHidden(target, new String[] { "A", "B" }, null, 1, 10, 0, 0);

        assertEquals(2, wb.getNumberOfSheets());
        assertSame(hidden, wb.getSheet("combo_0_0"));
        assertTrue(wb.isSheetHidden(wb.getSheetIndex(hidden)));
        assertEquals(1, target.getDataValidations().size());
    }

    @Test
    @DisplayName("B04-TC-05 畸形公式无前缀/空前缀：解析 null 后走安全兜底路径")
    void malformedFormulaFallsBackSafely() throws Exception
    {
        XSSFWorkbook wb = new XSSFWorkbook();
        Sheet target = wb.createSheet("target");
        Name name = wb.createName();
        name.setNameName("combo_0_0_data");
        name.setRefersToFormula("combo_0_0!$A$1:$A$2");
        overwriteFormula(name, "!$A$1");
        ExcelUtil<Object> util = utilWith(wb);

        util.setXSSFValidationWithHidden(target, new String[] { "X", "Y" }, null, 1, 10, 0, 0);

        Sheet hidden = wb.getSheet("combo_0_0");
        assertNotNull(hidden);
        assertTrue(wb.isSheetHidden(wb.getSheetIndex(hidden)));
        assertEquals("X", hidden.getRow(0).getCell(0).getStringCellValue());
        assertEquals(1, target.getDataValidations().size());
        assertNoNameDuplicates(wb, "combo_0_0_data");
    }

    @Test
    @DisplayName("B04-TC-05b 畸形公式且同名隐藏表已存在：复用既有表不抛异常")
    void malformedFormulaReusesExistingHiddenSheet() throws Exception
    {
        XSSFWorkbook wb = new XSSFWorkbook();
        Sheet target = wb.createSheet("target");
        Sheet hidden = wb.createSheet("combo_0_0");
        hidden.createRow(0).createCell(0).setCellValue("old");
        Name name = wb.createName();
        name.setNameName("combo_0_0_data");
        name.setRefersToFormula("combo_0_0!$A$1:$A$1");
        overwriteFormula(name, "$A$1");
        ExcelUtil<Object> util = utilWith(wb);

        util.setXSSFValidationWithHidden(target, new String[] { "X", "Y" }, null, 1, 10, 0, 0);

        assertEquals(2, wb.getNumberOfSheets());
        assertSame(hidden, wb.getSheet("combo_0_0"));
        assertEquals("X", hidden.getRow(0).getCell(0).getStringCellValue());
        assertEquals("Y", hidden.getRow(1).getCell(0).getStringCellValue());
        assertEquals(1, target.getDataValidations().size());
    }
}
