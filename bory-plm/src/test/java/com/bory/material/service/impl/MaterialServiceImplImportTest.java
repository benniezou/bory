package com.bory.material.service.impl;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.material.domain.Material;
import com.bory.material.domain.vo.MaterialExcelVO;
import com.bory.material.mapper.MaterialBomItemMapper;
import com.bory.material.mapper.MaterialBomMapper;
import com.bory.material.mapper.MaterialBomSubstituteMapper;
import com.bory.material.mapper.MaterialDrawingMapper;
import com.bory.material.mapper.MaterialMapper;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.system.mapper.SysDictDataMapper;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDeleteLogService;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.transaction.PlatformTransactionManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Q052 物料主档 Excel 导入：
 * 编码留空新增（编码仍由编码中心发号）、已存在编码在 updateSupport 下覆盖更新、
 * 分类/单位按字典名称或 dict_code 解析（字典外/停用值判失败行）、模板列与解析往返一致。
 */
class MaterialServiceImplImportTest
{
    private MaterialMapper materialMapper;

    private BusinessNumberService businessNumberService;

    private SysDictDataMapper dictDataMapper;

    private MaterialServiceImpl service;

    @BeforeEach
    void setUp()
    {
        // Q053 起 insertMaterial 走 LambdaQueryWrapper 查重，需先注册实体表元数据
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), Material.class);
        materialMapper = mock(MaterialMapper.class);
        businessNumberService = mock(BusinessNumberService.class);
        dictDataMapper = mock(SysDictDataMapper.class);
        service = new MaterialServiceImpl();
        inject("materialMapper", materialMapper);
        inject("bomMapper", mock(MaterialBomMapper.class));
        inject("bomItemMapper", mock(MaterialBomItemMapper.class));
        inject("bomSubstituteMapper", mock(MaterialBomSubstituteMapper.class));
        inject("drawingMapper", mock(MaterialDrawingMapper.class));
        inject("businessNumberService", businessNumberService);
        inject("materialInfoFiller", mock(MaterialInfoFiller.class));
        inject("dictDataMapper", dictDataMapper);
        inject("deleteLogService", mock(ISysDeleteLogService.class));
        inject("materialReferenceGuards", List.of());
        inject("transactionManager", mock(PlatformTransactionManager.class));
        stubDicts();
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = MaterialServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    /** 单位字典：100=个；分类字典：5=机加工件 */
    private void stubDicts()
    {
        when(dictDataMapper.selectDictDataByType("erp_material_unit"))
                .thenReturn(List.of(dict(100L, "个", "erp_material_unit")));
        when(dictDataMapper.selectDictDataByType("erp_material_category"))
                .thenReturn(List.of(dict(5L, "机加工件", "erp_material_category")));
        when(dictDataMapper.selectDictDataById(100L))
                .thenReturn(dict(100L, "个", "erp_material_unit"));
        when(dictDataMapper.selectDictDataById(5L))
                .thenReturn(dict(5L, "机加工件", "erp_material_category"));
    }

    private SysDictData dict(Long code, String label, String type)
    {
        SysDictData data = new SysDictData();
        data.setDictCode(code);
        data.setDictLabel(label);
        data.setDictType(type);
        data.setStatus("0");
        return data;
    }

    private MaterialExcelVO row(String code, String name, String unit, String category, String status)
    {
        MaterialExcelVO vo = new MaterialExcelVO();
        vo.setMaterialCode(code);
        vo.setMaterialName(name);
        vo.setUnit(unit);
        vo.setCategory(category);
        vo.setStatus(status);
        return vo;
    }

    private Material existing(long id, String code)
    {
        Material material = new Material();
        material.setId(id);
        material.setMaterialCode(code);
        material.setMaterialName("旧名称");
        material.setBaseUnitId(100L);
        return material;
    }

    @Test
    void emptyImportRejected()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.importMaterial(Collections.emptyList(), false));
        assertTrue(ex.getMessage().contains("导入数据为空"));
    }

    @Test
    void headerMismatchRowRejected()
    {
        List<MaterialExcelVO> list = new ArrayList<>();
        list.add(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.importMaterial(list, false));
        assertTrue(ex.getMessage().contains("表头与导入模板不一致"));
    }

    @Test
    void blankCodeInsertsNewMaterialWithServerIssuedCode()
    {
        when(materialMapper.selectList(any())).thenReturn(List.of());
        when(businessNumberService.generate(anyString(), any(), any())).thenReturn("M20261208001");
        when(materialMapper.insert(any(Material.class))).thenReturn(1);

        MaterialExcelVO data = row(null, "轴承 6204", "个", "机加工件", null);
        data.setMaterialType("原材料");
        data.setIsBatch("否");

        String message;
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            message = service.importMaterial(List.of(data), false);
        }
        assertTrue(message.contains("新增 1 条"), message);
        ArgumentCaptor<Material> captor = ArgumentCaptor.forClass(Material.class);
        verify(materialMapper).insert(captor.capture());
        Material saved = captor.getValue();
        assertEquals("M20261208001", saved.getMaterialCode());
        assertEquals(100L, saved.getBaseUnitId());
        assertEquals(5L, saved.getCategoryId());
        assertEquals("1", saved.getMaterialType());
        assertEquals("0", saved.getIsBatch());
        assertEquals("0", saved.getStatus());
    }

    @Test
    void existingCodeWithUpdateSupportOverwritesAndKeepsBlankColumns()
    {
        when(materialMapper.selectList(any())).thenReturn(List.of(existing(7L, "M-001")));
        when(materialMapper.selectById(7L)).thenReturn(existing(7L, "M-001"));
        when(materialMapper.updateById(any(Material.class))).thenReturn(1);

        // 编码大小写不敏感匹配；名称留空保持原值
        String message;
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            message = service.importMaterial(List.of(row("m-001", null, null, null, "停用")), true);
        }
        assertTrue(message.contains("更新 1 条"), message);
        ArgumentCaptor<Material> captor = ArgumentCaptor.forClass(Material.class);
        verify(materialMapper).updateById(captor.capture());
        Material update = captor.getValue();
        assertEquals(7L, update.getId());
        assertNull(update.getMaterialCode());
        assertNull(update.getMaterialName());
        assertEquals("1", update.getStatus());
    }

    @Test
    void existingCodeRejectedWhenUpdateNotSupported()
    {
        when(materialMapper.selectList(any())).thenReturn(List.of(existing(7L, "M-001")));

        String message = service.importMaterial(List.of(row("M-001", "改名", "个", null, null)), false);
        assertTrue(message.contains("失败 1 条"), message);
        assertTrue(message.contains("物料编码已存在"), message);
        verify(materialMapper, never()).insert(any(Material.class));
        verify(materialMapper, never()).updateById(any(Material.class));
    }

    @Test
    void validationFailuresReportedPerRow()
    {
        when(materialMapper.selectList(any())).thenReturn(List.of(existing(7L, "M-001")));

        List<MaterialExcelVO> list = new ArrayList<>();
        // 1. 编码不存在：物料编码由系统发号，不接受自定义新码
        list.add(row("M-404", "物料甲", "个", null, null));
        // 2. 新增缺名称
        list.add(row(null, null, "个", null, null));
        // 3. 单位不在字典内
        list.add(row(null, "物料乙", "吨", null, null));
        // 4. 分类不在字典内
        list.add(row("M-001", "物料丙", "个", "不存在类", null));
        // 5. 文件内编码重复（与第4行同为 M-001）
        list.add(row("M-001", "物料丁", "个", null, null));

        String message = service.importMaterial(list, true);
        assertTrue(message.contains("失败 5 条"), message);
        assertTrue(message.contains("物料编码不存在"), message);
        assertTrue(message.contains("物料名称不能为空"), message);
        assertTrue(message.contains("基本计量单位不存在或已停用"), message);
        assertTrue(message.contains("物料分类不存在或已停用"), message);
        assertTrue(message.contains("物料编码重复"), message);
        verify(materialMapper, never()).insert(any(Material.class));
        verify(businessNumberService, never()).generate(anyString(), any(), any());
    }

    @Test
    void templateHeadersRoundTripWithImportParser() throws Exception
    {
        // 1. 生成模板并校验列头
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        HttpServletResponse response = mockResponse(bytes);
        new ExcelUtil<>(MaterialExcelVO.class).importTemplateExcel(response, "物料主档");
        byte[] template = bytes.toByteArray();
        assertTrue(template.length > 0, "模板应写出非空字节");
        String[] expected = {"物料编码", "物料名称", "规格型号", "物料分类", "物料属性",
                "基本计量单位", "批次管理", "序列号管理", "物料状态", "备注"};
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(template)))
        {
            Sheet sheet = workbook.getSheetAt(0);
            Row header = sheet.getRow(0);
            for (int i = 0; i < expected.length; i++)
            {
                assertEquals(expected[i], header.getCell(i).getStringCellValue());
            }
        }

        // 2. 按模板列头填一行数据，导入解析应映射回 VO 字段
        try (Workbook workbook = new XSSFWorkbook())
        {
            Sheet sheet = workbook.createSheet("物料主档");
            Row header = sheet.createRow(0);
            for (int i = 0; i < expected.length; i++)
            {
                header.createCell(i).setCellValue(expected[i]);
            }
            Row data = sheet.createRow(1);
            data.createCell(0).setCellValue("M-001");
            data.createCell(1).setCellValue("轴承 6204");
            data.createCell(2).setCellValue("62xx");
            data.createCell(3).setCellValue("机加工件");
            data.createCell(4).setCellValue("原材料");
            data.createCell(5).setCellValue("个");
            data.createCell(6).setCellValue("否");
            data.createCell(7).setCellValue("否");
            data.createCell(8).setCellValue("正常");
            data.createCell(9).setCellValue("导入测试");
            ByteArrayOutputStream filled = new ByteArrayOutputStream();
            workbook.write(filled);

            List<MaterialExcelVO> parsed =
                    new ExcelUtil<>(MaterialExcelVO.class).importExcel(new ByteArrayInputStream(filled.toByteArray()));
            assertEquals(1, parsed.size());
            MaterialExcelVO vo = parsed.get(0);
            assertEquals("M-001", vo.getMaterialCode());
            assertEquals("轴承 6204", vo.getMaterialName());
            assertEquals("62xx", vo.getSpecModel());
            assertEquals("机加工件", vo.getCategory());
            assertEquals("个", vo.getUnit());
            assertEquals("正常", vo.getStatus());
        }
    }

    private HttpServletResponse mockResponse(ByteArrayOutputStream out) throws Exception
    {
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(response.getOutputStream()).thenReturn(new ServletOutputStream()
        {
            @Override
            public void write(int b)
            {
                out.write(b);
            }

            @Override
            public boolean isReady()
            {
                return true;
            }

            @Override
            public void setWriteListener(WriteListener listener)
            {
            }
        });
        return response;
    }
}
