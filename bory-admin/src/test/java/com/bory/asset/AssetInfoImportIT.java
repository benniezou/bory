package com.bory.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.bory.asset.domain.vo.AssetInfoExcelVO;
import com.bory.asset.service.IAssetInfoService;
import com.bory.common.utils.poi.ExcelUtil;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * 资产台账 Excel 导入验证。
 * <p>
 * 导入实现内含逐行 {@code TransactionTemplate}，测试类不能包 {@code @Transactional}：
 * 内层 REQUIRED 会加入外层事务，单行失败即把整个测试事务标记 rollback-only，
 * 后续行无法继续。因此这里用固定编号前缀 {@code ITIMP-} 造数，
 * 测试结束物理清理，全部行显式指定编号、不消耗发号流水。
 * </p>
 * 手工运行：{@code mvn -o -pl bory-admin -Dtest=AssetInfoImportIT test}
 *
 * @author bory
 * @date 2026-12-04
 */
@SpringBootTest
class AssetInfoImportIT
{
    /** 测试数据编号前缀，清理与断言都依赖它 */
    private static final String CODE_PREFIX = "ITIMP-";

    /** 办公用房：启用末级分类，带默认折旧口径（240 月 / 5%） */
    private static final String CATEGORY_CODE = "A0101";

    @Autowired
    private IAssetInfoService assetInfoService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanup()
    {
        jdbcTemplate.update("delete from asset_info where asset_code like ?", CODE_PREFIX + "%");
    }

    private AssetInfoExcelVO row(String code, String name)
    {
        AssetInfoExcelVO vo = new AssetInfoExcelVO();
        vo.setAssetCode(code);
        vo.setAssetName(name);
        // 通用资产：地点用途白名单放行，避免测试受区域用途限制
        vo.setAssetCategory("通用资产");
        vo.setCategoryCode(CATEGORY_CODE);
        vo.setOriginalValue(new BigDecimal("1000.00"));
        vo.setUnit("台");
        return vo;
    }

    @Test
    void importAsset_shouldInsertNewAsset_withChineseCategoryName()
    {
        String message = assetInfoService.importAsset(List.of(row(CODE_PREFIX + "001", "导入测试资产")), false);
        assertTrue(message.contains("新增 1 条"), message);
        assertEquals(1, jdbcTemplate.queryForObject(
                "select count(*) from asset_info where asset_code = ?", Integer.class, CODE_PREFIX + "001"));
        // 大类中文名解析为业务码，折旧参数走分类口径兜底
        assertEquals("GENERAL", jdbcTemplate.queryForObject(
                "select asset_category from asset_info where asset_code = ?", String.class, CODE_PREFIX + "001"));
        assertEquals(240, jdbcTemplate.queryForObject(
                "select useful_life_months from asset_info where asset_code = ?", Integer.class, CODE_PREFIX + "001"));
        // 取得方式留空：新增按内购（国内采购）兜底
        assertEquals("DOMESTIC", jdbcTemplate.queryForObject(
                "select acquisition_type from asset_info where asset_code = ?", String.class, CODE_PREFIX + "001"));
    }

    /** 取得方式兼容字典中文名：填「外购」落库为 OVERSEAS */
    @Test
    void importAsset_shouldResolveChineseAcquisitionType()
    {
        AssetInfoExcelVO vo = row(CODE_PREFIX + "007", "外购资产");
        vo.setAcquisitionType("外购");
        String message = assetInfoService.importAsset(List.of(vo), false);
        assertTrue(message.contains("新增 1 条"), message);
        assertEquals("OVERSEAS", jdbcTemplate.queryForObject(
                "select acquisition_type from asset_info where asset_code = ?", String.class, CODE_PREFIX + "007"));
    }

    /** 导入更新未填取得方式时沿用库内值，不被静默改回内购 */
    @Test
    void importAsset_updateWithoutAcquisitionType_shouldKeepExisting()
    {
        AssetInfoExcelVO first = row(CODE_PREFIX + "008", "投入资产");
        first.setAcquisitionType("投入");
        assetInfoService.importAsset(List.of(first), false);

        String message = assetInfoService.importAsset(List.of(row(CODE_PREFIX + "008", "投入资产-改名")), true);
        assertTrue(message.contains("更新 1 条"), message);
        assertEquals("CONTRIBUTED", jdbcTemplate.queryForObject(
                "select acquisition_type from asset_info where asset_code = ?", String.class, CODE_PREFIX + "008"));
    }

    /**
     * 历史迁移快照：累计折旧/净值/折旧开始日期/状态按导入值落库，不从零起算；
     * 净值留空时按 原值-累计折旧 兜底；普通导入不传快照时行为不变（0 / 原值）。
     */
    @Test
    void importAsset_shouldPersistDepreciationSnapshot()
    {
        AssetInfoExcelVO snapshot = row(CODE_PREFIX + "009", "历史迁移资产");
        snapshot.setResidualRate(new BigDecimal("10"));
        snapshot.setUsefulLifeMonths(120);
        snapshot.setDepreciationMethod("直线法");
        snapshot.setDepreciationStartRule("人工指定");
        snapshot.setDepreciationStartDate("2001-09-30");
        snapshot.setAccumulatedDepreciation(new BigDecimal("900.00"));
        snapshot.setNetValue(new BigDecimal("100.00"));
        snapshot.setAssetStatus("在用");

        AssetInfoExcelVO netBlank = row(CODE_PREFIX + "010", "净值留空资产");
        netBlank.setResidualRate(new BigDecimal("10"));
        netBlank.setUsefulLifeMonths(120);
        netBlank.setDepreciationMethod("直线法");
        netBlank.setAccumulatedDepreciation(new BigDecimal("300.00"));

        AssetInfoExcelVO plain = row(CODE_PREFIX + "011", "普通导入资产");

        String message = assetInfoService.importAsset(List.of(snapshot, netBlank, plain), false);
        assertTrue(message.contains("新增 3 条"), message);

        Map<String, Object> snap = jdbcTemplate.queryForMap(
                "select accumulated_depreciation, net_value, residual_value, depreciation_start_date, asset_status"
                        + " from asset_info where asset_code = ?", CODE_PREFIX + "009");
        assertEquals(0, new BigDecimal("900.00").compareTo((BigDecimal) snap.get("accumulated_depreciation")));
        assertEquals(0, new BigDecimal("100.00").compareTo((BigDecimal) snap.get("net_value")));
        assertEquals(0, new BigDecimal("100.00").compareTo((BigDecimal) snap.get("residual_value")));
        assertEquals("IN_USE", snap.get("asset_status"));
        assertNotNull(snap.get("depreciation_start_date"));

        BigDecimal netBlankValue = jdbcTemplate.queryForObject(
                "select net_value from asset_info where asset_code = ?", BigDecimal.class, CODE_PREFIX + "010");
        assertEquals(0, new BigDecimal("700.00").compareTo(netBlankValue));

        Map<String, Object> normal = jdbcTemplate.queryForMap(
                "select accumulated_depreciation, net_value from asset_info where asset_code = ?", CODE_PREFIX + "011");
        assertEquals(0, BigDecimal.ZERO.compareTo((BigDecimal) normal.get("accumulated_depreciation")));
        assertEquals(0, new BigDecimal("1000.00").compareTo((BigDecimal) normal.get("net_value")));
    }

    @Test
    void importAsset_duplicateWithoutUpdateSupport_shouldFailAndKeepOriginal()
    {
        assetInfoService.importAsset(List.of(row(CODE_PREFIX + "002", "第一版")), false);
        String message = assetInfoService.importAsset(List.of(row(CODE_PREFIX + "002", "第二版")), false);
        assertTrue(message.contains("失败 1 条"), message);
        assertTrue(message.contains("已存在"), message);
        assertEquals("第一版", jdbcTemplate.queryForObject(
                "select asset_name from asset_info where asset_code = ?", String.class, CODE_PREFIX + "002"));
    }

    @Test
    void importAsset_duplicateWithUpdateSupport_shouldUpdateName()
    {
        assetInfoService.importAsset(List.of(row(CODE_PREFIX + "003", "旧名称")), false);
        String message = assetInfoService.importAsset(List.of(row(CODE_PREFIX + "003", "新名称")), true);
        assertTrue(message.contains("更新 1 条"), message);
        assertEquals("新名称", jdbcTemplate.queryForObject(
                "select asset_name from asset_info where asset_code = ?", String.class, CODE_PREFIX + "003"));
    }

    @Test
    void importAsset_unknownCategoryCode_shouldReportRowFailure()
    {
        AssetInfoExcelVO bad = row(CODE_PREFIX + "004", "坏分类");
        bad.setCategoryCode("NOT_EXIST_CODE");
        String message = assetInfoService.importAsset(List.of(bad), false);
        assertTrue(message.contains("失败 1 条"), message);
        assertTrue(message.contains("资产分类编码不存在"), message);
    }

    @Test
    void importAsset_shouldResolveDeptAndSiteByBusinessKey()
    {
        AssetInfoExcelVO vo = row(CODE_PREFIX + "005", "归属解析");
        vo.setDeptName(jdbcTemplate.queryForObject(
                "select dept_name from sys_dept where del_flag = '0' and status = '0' limit 1", String.class));
        vo.setSiteCode(jdbcTemplate.queryForObject(
                "select site_code from site where del_flag = '0' and status = 'ENABLED' limit 1", String.class));
        String message = assetInfoService.importAsset(List.of(vo), false);
        assertTrue(message.contains("新增 1 条"), message);
        assertNotNull(jdbcTemplate.queryForObject(
                "select dept_id from asset_info where asset_code = ?", Long.class, CODE_PREFIX + "005"));
        assertNotNull(jdbcTemplate.queryForObject(
                "select site_id from asset_info where asset_code = ?", Long.class, CODE_PREFIX + "005"));
    }

    /**
     * 模板下发 → 按实际表头回填一行 → 读回导入，验证「下载模板→填写→导入」全链路可用，
     * 防止 @Excel(name) 与导入解析表头不一致时模板白白作废。
     */
    @Test
    void importTemplate_shouldBeReadable_andFeedImport() throws Exception
    {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new ExcelUtil<>(AssetInfoExcelVO.class).importTemplateExcel(response, "资产台账");
        byte[] bytes = response.getContentAsByteArray();
        assertTrue(bytes.length > 0, "模板应输出 Excel 二进制");

        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes)))
        {
            Sheet sheet = workbook.getSheetAt(0);
            Map<String, Integer> colByHeader = new HashMap<>();
            for (Cell cell : sheet.getRow(0))
            {
                colByHeader.put(cell.getStringCellValue(), cell.getColumnIndex());
            }
            Row row = sheet.createRow(1);
            row.createCell(colByHeader.get("资产编号")).setCellValue(CODE_PREFIX + "006");
            row.createCell(colByHeader.get("资产名称")).setCellValue("模板回读资产");
            row.createCell(colByHeader.get("资产大类")).setCellValue("通用资产");
            row.createCell(colByHeader.get("资产分类编码")).setCellValue(CATEGORY_CODE);
            row.createCell(colByHeader.get("原值")).setCellValue(500.00);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            bytes = out.toByteArray();
        }

        List<AssetInfoExcelVO> rows = new ExcelUtil<>(AssetInfoExcelVO.class)
                .importExcel(new ByteArrayInputStream(bytes));
        assertEquals(1, rows.size());
        assertEquals(CODE_PREFIX + "006", rows.get(0).getAssetCode());
        assertEquals("模板回读资产", rows.get(0).getAssetName());

        String message = assetInfoService.importAsset(rows, false);
        assertTrue(message.contains("新增 1 条"), message);
    }
}
