package com.bory.fms.asset.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.fms.asset.domain.AssetCategory;
import com.bory.fms.asset.domain.AssetDepreciationDetail;
import com.bory.fms.asset.domain.AssetInfo;
import com.bory.fms.asset.domain.dto.AssetInfoSaveDTO;
import com.bory.fms.asset.mapper.AssetDepreciationDetailMapper;
import com.bory.fms.asset.mapper.AssetInfoMapper;
import com.bory.fms.asset.service.IAssetCategoryDepreciationService;
import com.bory.fms.asset.service.IAssetCategoryService;
import com.bory.system.number.service.BusinessNumberService;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * EAM-02 / EAM-07 U02：bundle 写链归一。
 * <p>
 * 资产建档/编辑不再接收设备扩展与可生产产品，必须在任何落库前显式拒绝；
 * 独立旧设备台账 Chain（Controller/Service/Mapper/实体）与前端旧表单必须清零。
 * </p>
 */
class AssetBundleWriteChainGuardTest
{
    private static final Long CATEGORY_ID = 9L;
    private static final String GUARD_TEST_NAME = "AssetBundleWriteChainGuardTest.java";
    private static final String EQUIPMENT_REJECT_MSG =
            "设备技术档案由 EAM 设备档案统一维护，资产建档不接收设备扩展信息";
    private static final String PRODUCTS_REJECT_MSG =
            "可生产产品由 EAM 设备档案统一维护，资产建档不接收";
    private static final String UPDATE_REJECT_MSG =
            "主档编辑不支持维护扩展/产品/采购关联；设备技术档案请在 EAM 设备档案维护";

    private static final ObjectMapper JSON = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private static final Pattern LEGACY_CODE = Pattern.compile(
            "\\b(?:IAssetEquipmentInfoService"
                    + "|AssetEquipmentInfo(?:Mapper|ServiceImpl|Controller)?"
                    + "|AssetEquipmentProductRelation(?:Mapper)?"
                    + "|AssetEquipmentInspectionBinding(?:Mapper)?"
                    + "|AssetEquipmentBundleDTO)\\b"
                    + "|/asset/equipment"
                    + "|asset_equipment_info|asset_equipment_product_relation|md_equipment_inspection_binding");

    private static final List<String> DELETED_BACKEND_PATHS = List.of(
            "bory-admin/src/main/java/com/bory/web/controller/asset/base/AssetEquipmentInfoController.java",
            "bory-fms/src/main/java/com/bory/fms/asset/domain/AssetEquipmentInfo.java",
            "bory-fms/src/main/java/com/bory/fms/asset/domain/AssetEquipmentInspectionBinding.java",
            "bory-fms/src/main/java/com/bory/fms/asset/domain/AssetEquipmentProductRelation.java",
            "bory-fms/src/main/java/com/bory/fms/asset/domain/dto/AssetEquipmentBundleDTO.java",
            "bory-fms/src/main/java/com/bory/fms/asset/mapper/AssetEquipmentInfoMapper.java",
            "bory-fms/src/main/java/com/bory/fms/asset/mapper/AssetEquipmentInspectionBindingMapper.java",
            "bory-fms/src/main/java/com/bory/fms/asset/mapper/AssetEquipmentProductRelationMapper.java",
            "bory-fms/src/main/java/com/bory/fms/asset/service/IAssetEquipmentInfoService.java",
            "bory-fms/src/main/java/com/bory/fms/asset/service/impl/AssetEquipmentInfoServiceImpl.java");

    private static final List<String> DELETED_FRONTEND_PATHS = List.of(
            "bory-ui/src/views/gad/asset/base/info/components/EquipmentForm.vue",
            "bory-ui/src/views/gad/asset/base/info/components/ProductEditor.vue");

    private AssetInfoMapper assetInfoMapper;
    private IAssetCategoryService categoryService;
    private IAssetCategoryDepreciationService categoryDepreciationService;
    private BusinessNumberService businessNumberService;
    private AssetDepreciationDetailMapper depreciationDetailMapper;
    private AssetInfoServiceImpl service;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, AssetInfo.class);
        TableInfoHelper.initTableInfo(assistant, AssetDepreciationDetail.class);
    }

    @BeforeEach
    void setUp()
    {
        assetInfoMapper = mock(AssetInfoMapper.class);
        categoryService = mock(IAssetCategoryService.class);
        categoryDepreciationService = mock(IAssetCategoryDepreciationService.class);
        businessNumberService = mock(BusinessNumberService.class);
        depreciationDetailMapper = mock(AssetDepreciationDetailMapper.class);
        service = new AssetInfoServiceImpl();
        inject("assetInfoMapper", assetInfoMapper);
        inject("categoryService", categoryService);
        inject("categoryDepreciationService", categoryDepreciationService);
        inject("businessNumberService", businessNumberService);
        inject("depreciationDetailMapper", depreciationDetailMapper);

        AssetCategory category = new AssetCategory();
        category.setId(CATEGORY_ID);
        category.setCategoryCode("JX");
        category.setCategoryName("机械类");
        when(categoryService.requireEnabledLeafCategory(CATEGORY_ID)).thenReturn(category);
        when(businessNumberService.generate(any(), any())).thenReturn("JX-202612-00001");
        when(categoryDepreciationService.selectEnabledByCategoryId(CATEGORY_ID)).thenReturn(null);
    }

    @Test
    void insertRejectsEquipmentPayloadBeforeAnyWrite() throws Exception
    {
        AssetInfoSaveDTO dto = validBaseDto("EQUIPMENT");
        dto.setCategoryId(null);
        withJson(dto, "{\"equipment\":{\"equipmentType\":\"PRODUCTION\"}}");

        ServiceException e = assertThrows(ServiceException.class, () -> service.insertAsset(dto));

        assertEquals(EQUIPMENT_REJECT_MSG, e.getMessage());
        verifyNoInteractions(categoryService, assetInfoMapper);
    }

    @Test
    void insertRejectsProductsPayloadBeforeAnyWrite() throws Exception
    {
        AssetInfoSaveDTO dto = validBaseDto("EQUIPMENT");
        dto.setCategoryId(null);
        withJson(dto, "{\"products\":[{\"materialId\":1001}]}");

        ServiceException e = assertThrows(ServiceException.class, () -> service.insertAsset(dto));

        assertEquals(PRODUCTS_REJECT_MSG, e.getMessage());
        verifyNoInteractions(categoryService, assetInfoMapper);
    }

    @Test
    void insertAllowsEquipmentCategoryWithoutLegacyBundle() throws Exception
    {
        when(assetInfoMapper.insert(any(AssetInfo.class))).thenAnswer(invocation ->
        {
            invocation.getArgument(0, AssetInfo.class).setId(301L);
            return 1;
        });

        Long id = service.insertAsset(validBaseDto("EQUIPMENT"));

        assertEquals(301L, id);
        verify(assetInfoMapper).insert(any(AssetInfo.class));
    }

    @Test
    void updateRejectsEquipmentPayload() throws Exception
    {
        when(assetInfoMapper.selectByIdForUpdate(7L)).thenReturn(existingAsset());
        AssetInfoSaveDTO dto = validBaseDto("GENERAL");
        dto.setId(7L);
        dto.setAssetCode(existingAsset().getAssetCode());
        withJson(dto, "{\"equipment\":{\"equipmentType\":\"PRODUCTION\"}}");

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateAsset(dto));

        assertEquals(UPDATE_REJECT_MSG, e.getMessage());
        verify(assetInfoMapper, never()).update(any(), any());
    }

    @Test
    void updateRejectsProductsPayload() throws Exception
    {
        when(assetInfoMapper.selectByIdForUpdate(7L)).thenReturn(existingAsset());
        AssetInfoSaveDTO dto = validBaseDto("GENERAL");
        dto.setId(7L);
        dto.setAssetCode(existingAsset().getAssetCode());
        withJson(dto, "{\"products\":[{\"materialId\":1001}]}");

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateAsset(dto));

        assertEquals(UPDATE_REJECT_MSG, e.getMessage());
        verify(assetInfoMapper, never()).update(any(), any());
    }

    @Test
    void legacyEquipmentBundleWriteChainIsGoneFromRepo() throws IOException
    {
        Path repo = repoRoot();
        ScanResult result = scan(repo);

        assertTrue(result.modules() >= 15, "扫描模块过少，路径解析失效：" + result.modules());
        assertTrue(result.javaFiles() >= 3000, "扫描 Java 文件过少，扫描器失效：" + result.javaFiles());
        assertTrue(result.violations().isEmpty(),
                "旧设备 bundle 写链已归零，违规引用：\n" + String.join("\n", result.violations()));
        for (String rel : DELETED_BACKEND_PATHS)
        {
            assertFalse(Files.exists(repo.resolve(rel)), rel + " 应已删除（旧设备台账写链已退役）");
        }
        for (String rel : DELETED_FRONTEND_PATHS)
        {
            assertFalse(Files.exists(repo.resolve(rel)), rel + " 应已删除（设备档案由 EAM 维护）");
        }
        assertMissingTokens(repo.resolve(
                "bory-fms/src/main/java/com/bory/fms/asset/service/impl/AssetInfoServiceImpl.java"),
                List.of("equipmentMapper", "productMapper", "materialRefQueryPort", "saveProducts",
                        "AssetEquipmentInfo", "AssetEquipmentProductRelation"));
        assertMissingTokens(repo.resolve(
                "bory-ui/src/views/gad/asset/base/info/components/AssetFormDrawer.vue"),
                List.of("EquipmentForm", "ProductEditor", "payload.equipment", "payload.products",
                        "form.equipment", "form.products", "validateExtension"));
        assertMissingTokens(repo.resolve(
                "bory-ui/src/views/gad/asset/base/info/components/AssetDetailDrawer.vue"),
                List.of("detail.equipment", "detail.products", "erp_asset_running_status"));
        assertMissingTokens(repo.resolve("bory-ui/src/types/api/gad/asset/base/info.ts"),
                List.of("AssetEquipmentInfo", "AssetEquipmentProductRelation", "equipment?:", "products?:"));
    }

    @Test
    void scannerDetectsSyntheticLegacyWriteChain(@TempDir Path tempDir) throws IOException
    {
        write(tempDir.resolve("bory-fms/src/main/java/com/bory/fms/FakeEquipmentWriter.java"),
                "package com.bory.fms;\nclass FakeEquipmentWriter { AssetEquipmentInfoMapper mapper; }\n");
        write(tempDir.resolve("bory-admin/src/main/java/com/bory/web/FakeEquipmentController.java"),
                "package com.bory.web;\n@RequestMapping(\"/asset/equipment\")\nclass FakeEquipmentController {}\n");
        write(tempDir.resolve("bory-eam/src/main/java/com/bory/eam/FakeTableRef.java"),
                "package com.bory.eam;\nclass FakeTableRef { String table = \"asset_equipment_info\"; }\n");

        ScanResult synthetic = scan(tempDir);

        assertEquals(3, synthetic.modules());
        assertEquals(3, synthetic.violations().size(), "合成违规应全部命中：" + synthetic.violations());
        assertTrue(synthetic.violations().stream().anyMatch(v -> v.contains("FakeEquipmentWriter.java")));
        assertTrue(synthetic.violations().stream().anyMatch(v -> v.contains("FakeEquipmentController.java")));
        assertTrue(synthetic.violations().stream().anyMatch(v -> v.contains("FakeTableRef.java")));
    }

    private static AssetInfoSaveDTO validBaseDto(String category)
    {
        AssetInfoSaveDTO dto = new AssetInfoSaveDTO();
        dto.setAssetName("测试资产");
        dto.setAssetCategory(category);
        dto.setCategoryId(CATEGORY_ID);
        dto.setAcquisitionType("DOMESTIC");
        dto.setOriginalValue(new BigDecimal("1000"));
        dto.setResidualRate(new BigDecimal("5"));
        dto.setUsefulLifeMonths(120);
        return dto;
    }

    private static AssetInfo existingAsset()
    {
        AssetInfo existing = new AssetInfo();
        existing.setId(7L);
        existing.setAssetCode("JX-202612-00001");
        existing.setAssetName("测试资产");
        existing.setAssetCategory("GENERAL");
        existing.setCategoryId(CATEGORY_ID);
        existing.setCategoryCode("JX");
        existing.setCategoryName("机械类");
        existing.setAcquisitionType("DOMESTIC");
        existing.setOriginalValue(new BigDecimal("1000"));
        existing.setResidualRate(new BigDecimal("5"));
        existing.setUsefulLifeMonths(120);
        existing.setDepreciationMethod("STRAIGHT_LINE");
        existing.setDepreciationStartRule("NEXT_MONTH");
        existing.setAssetStatus("IDLE");
        existing.setDelFlag("0");
        return existing;
    }

    private static AssetInfoSaveDTO withJson(AssetInfoSaveDTO dto, String json) throws IOException
    {
        return JSON.readerForUpdating(dto).readValue(json);
    }

    private void inject(String field, Object value)
    {
        try
        {
            java.lang.reflect.Field f = AssetInfoServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static void assertMissingTokens(Path file, List<String> tokens) throws IOException
    {
        assertTrue(Files.isRegularFile(file), "缺少文件：" + file);
        String content = Files.readString(file);
        for (String token : tokens)
        {
            assertFalse(content.contains(token), file.getFileName() + " 仍包含旧写链标记：" + token);
        }
    }

    private static void write(Path file, String content) throws IOException
    {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private static ScanResult scan(Path repo) throws IOException
    {
        List<Path> modules;
        try (Stream<Path> stream = Files.list(repo))
        {
            modules = stream.filter(Files::isDirectory)
                    .filter(p -> p.getFileName().toString().startsWith("bory-"))
                    .filter(p -> Files.isDirectory(p.resolve("src/main/java"))
                            || Files.isDirectory(p.resolve("src/test/java")))
                    .sorted()
                    .toList();
        }
        if (modules.isEmpty())
        {
            throw new IllegalStateException("未找到 bory-* 模块：" + repo);
        }
        List<String> violations = new ArrayList<>();
        int javaFiles = 0;
        for (Path module : modules)
        {
            for (String sourceSet : List.of("src/main/java", "src/test/java"))
            {
                Path src = module.resolve(sourceSet);
                if (!Files.isDirectory(src))
                {
                    continue;
                }
                List<Path> files;
                try (Stream<Path> stream = Files.walk(src))
                {
                    files = stream.filter(Files::isRegularFile)
                            .filter(p -> p.toString().endsWith(".java"))
                            .sorted()
                            .toList();
                }
                for (Path file : files)
                {
                    javaFiles++;
                    if (GUARD_TEST_NAME.equals(file.getFileName().toString()))
                    {
                        continue;
                    }
                    String content = Files.readString(file);
                    if (LEGACY_CODE.matcher(content).find())
                    {
                        violations.add(normalize(repo.relativize(file)) + " 仍引用旧设备 bundle 写链或旧表");
                    }
                }
            }
            Path resources = module.resolve("src/main/resources");
            if (Files.isDirectory(resources))
            {
                List<Path> xmls;
                try (Stream<Path> stream = Files.walk(resources))
                {
                    xmls = stream.filter(Files::isRegularFile)
                            .filter(p -> p.toString().endsWith(".xml"))
                            .sorted()
                            .toList();
                }
                for (Path xml : xmls)
                {
                    if (LEGACY_CODE.matcher(Files.readString(xml)).find())
                    {
                        violations.add(normalize(repo.relativize(xml)) + " 仍引用旧设备 bundle 写链或旧表");
                    }
                }
            }
        }
        return new ScanResult(modules.size(), javaFiles, violations);
    }

    private static String normalize(Path path)
    {
        return path.toString().replace('\\', '/');
    }

    private static Path repoRoot()
    {
        Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int i = 0; i < 5 && dir != null; i++, dir = dir.getParent())
        {
            if (Files.isDirectory(dir.resolve("bory-fms/src/main/java/com/bory/fms")))
            {
                return dir;
            }
            if (Files.isDirectory(dir.resolve("src/main/java/com/bory/fms"))
                    && "bory-fms".equals(dir.getFileName().toString()))
            {
                return dir.getParent();
            }
        }
        throw new IllegalStateException(
                "未找到 bory-fms 源码根（自 " + System.getProperty("user.dir") + " 向上找）");
    }

    private record ScanResult(int modules, int javaFiles, List<String> violations)
    {
    }
}
