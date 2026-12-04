package com.bory.mold.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialBom;
import com.bory.material.mapper.MaterialBomMapper;
import com.bory.material.mapper.MaterialMapper;
import com.bory.mold.domain.Mold;
import com.bory.mold.domain.MoldComponent;
import com.bory.mold.domain.MoldFile;
import com.bory.mold.domain.MoldProduct;
import com.bory.mold.domain.dto.MoldComponentDTO;
import com.bory.mold.domain.dto.MoldFileDTO;
import com.bory.mold.domain.dto.MoldProductDTO;
import com.bory.mold.mapper.MoldComponentMapper;
import com.bory.mold.mapper.MoldFileMapper;
import com.bory.mold.mapper.MoldMapper;
import com.bory.mold.mapper.MoldProductMapper;
import com.bory.mold.service.impl.MoldComponentServiceImpl;
import com.bory.mold.service.impl.MoldFileServiceImpl;
import com.bory.mold.service.impl.MoldProductServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

/**
 * 适用产品 / 组件 / 附件服务单测（design §4.2.2 / §4.2.3）。
 * <p>
 * Mapper 全部用动态代理替身：SQL 语义（生成列唯一键、物理删除）由实库冒烟覆盖，
 * 这里锁定 Java 侧分支——默认项唯一与先清后置、重复组合预检与唯一键兜底、
 * 组件编号唯一与 current_life 不可写、附件服务端审计字段。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
class MoldRelationServiceTest
{
    private static final long MOLD_ID = 8001L;

    private static final long RELATION_ID = 9001L;

    private static final long MATERIAL_ID = 5001L;

    private static final long BOM_ID = 6001L;

    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        TableInfoHelper.initTableInfo(assistant, Mold.class);
        TableInfoHelper.initTableInfo(assistant, MoldProduct.class);
        TableInfoHelper.initTableInfo(assistant, MoldComponent.class);
        TableInfoHelper.initTableInfo(assistant, MoldFile.class);
    }

    // ------------------------------------------------------------------
    // 适用产品
    // ------------------------------------------------------------------

    @Test
    @DisplayName("产品：新增默认项时已有默认行被拒")
    void insertProductRejectsSecondDefault()
    {
        ProductFixture fixture = new ProductFixture();
        fixture.defaultCount = 1;
        MoldProductDTO dto = productDto();
        dto.setIsDefault(1);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().insertProduct(MOLD_ID, dto, "tester"));

        assertTrue(ex.getMessage().contains("仅允许一个默认适用产品"));
        assertNull(fixture.inserted);
    }

    @Test
    @DisplayName("产品：重复物料+BOM 组合被预检拦截")
    void insertProductRejectsDuplicateCombination()
    {
        ProductFixture fixture = new ProductFixture();
        fixture.combinationCount = 1;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().insertProduct(MOLD_ID, productDto(), "tester"));

        assertTrue(ex.getMessage().contains("相同的物料+BOM"));
        assertNull(fixture.inserted);
    }

    @Test
    @DisplayName("产品：插入撞唯一键时翻译为业务异常")
    void insertProductTranslatesDuplicateKey()
    {
        ProductFixture fixture = new ProductFixture();
        fixture.insertDuplicate = true;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().insertProduct(MOLD_ID, productDto(), "tester"));

        assertTrue(ex.getMessage().contains("相同的物料+BOM"));
    }

    @Test
    @DisplayName("产品：bom_id 为空时预检按 IS NULL 判重，且默认标志归一")
    void insertProductNormalizesNullBomAndDefaults()
    {
        ProductFixture fixture = new ProductFixture();
        MoldProductDTO dto = productDto();
        dto.setBomId(null);
        dto.setIsDefault(null);
        dto.setEnabled(null);

        fixture.service().insertProduct(MOLD_ID, dto, "tester");

        assertTrue(fixture.querySegments.get(0).contains("IS NULL"));
        MoldProduct written = fixture.inserted;
        assertNotNull(written);
        assertNull(written.getBomId());
        assertEquals(Integer.valueOf(0), written.getIsDefault());
        assertEquals(Integer.valueOf(1), written.getEnabled());
        assertEquals(Long.valueOf(MOLD_ID), written.getMoldId());
        assertEquals("tester", written.getCreateBy());
    }

    @Test
    @DisplayName("产品：BOM 不属于所选物料被拒")
    void insertProductRejectsForeignBom()
    {
        ProductFixture fixture = new ProductFixture();
        fixture.bom = bom(9999L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().insertProduct(MOLD_ID, productDto(), "tester"));

        assertTrue(ex.getMessage().contains("BOM 不属于所选物料"));
    }

    @Test
    @DisplayName("产品：物料不存在被拒")
    void insertProductRejectsMissingMaterial()
    {
        ProductFixture fixture = new ProductFixture();
        fixture.material = null;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().insertProduct(MOLD_ID, productDto(), "tester"));

        assertTrue(ex.getMessage().contains("适用物料不存在"));
    }

    @Test
    @DisplayName("产品：失效日期早于生效日期被拒")
    void insertProductRejectsInvertedDateRange()
    {
        ProductFixture fixture = new ProductFixture();
        MoldProductDTO dto = productDto();
        dto.setEffectiveDate(LocalDate.of(2027, 1, 1));
        dto.setExpiryDate(LocalDate.of(2026, 1, 1));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().insertProduct(MOLD_ID, dto, "tester"));

        assertTrue(ex.getMessage().contains("失效日期不能早于生效日期"));
    }

    @Test
    @DisplayName("产品：编辑置默认时先清同模具其他行，再置本行")
    void updateProductClearsOtherDefaultsFirst()
    {
        ProductFixture fixture = new ProductFixture();
        fixture.existing = product(0);
        MoldProductDTO dto = productDto();
        dto.setIsDefault(1);

        fixture.service().updateProduct(MOLD_ID, RELATION_ID, dto, "tester");

        assertEquals(2, fixture.updates.size());
        String clearSegment = fixture.updates.get(0).getSqlSegment();
        assertTrue(clearSegment.contains("id <>"), "第一条应为清其他默认行的更新：" + clearSegment);
        assertTrue(fixture.updates.get(0).getParamNameValuePairs().values().contains(0));
        String rowSegment = fixture.updates.get(1).getSqlSegment();
        assertTrue(rowSegment.contains("id ="), "第二条应为本行更新：" + rowSegment);
        assertTrue(fixture.updates.get(1).getParamNameValuePairs().values().contains(1));
    }

    @Test
    @DisplayName("产品：编辑非默认行不改默认标志为 1 时不清其他行")
    void updateProductWithoutDefaultDoesNotClearOthers()
    {
        ProductFixture fixture = new ProductFixture();
        fixture.existing = product(0);

        fixture.service().updateProduct(MOLD_ID, RELATION_ID, productDto(), "tester");

        assertEquals(1, fixture.updates.size());
    }

    @Test
    @DisplayName("产品：编辑目标行不存在时报业务异常")
    void updateProductRejectsMissingRow()
    {
        ProductFixture fixture = new ProductFixture();
        fixture.existing = null;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().updateProduct(MOLD_ID, RELATION_ID, productDto(), "tester"));

        assertTrue(ex.getMessage().contains("适用产品不存在"));
    }

    @Test
    @DisplayName("产品：编辑更新 0 行时报业务异常")
    void updateProductRejectsZeroRows()
    {
        ProductFixture fixture = new ProductFixture();
        fixture.existing = product(0);
        fixture.updateRows = 0;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().updateProduct(MOLD_ID, RELATION_ID, productDto(), "tester"));

        assertTrue(ex.getMessage().contains("适用产品不存在或已删除"));
    }

    // ------------------------------------------------------------------
    // 组件
    // ------------------------------------------------------------------

    @Test
    @DisplayName("组件：新增默认状态 NORMAL、数量 1、当前寿命归零")
    void insertComponentAppliesDefaults()
    {
        ComponentFixture fixture = new ComponentFixture();

        fixture.service().insertComponent(MOLD_ID, componentDto(), "tester");

        MoldComponent written = fixture.inserted;
        assertNotNull(written);
        assertEquals("NORMAL", written.getStatus());
        assertEquals(0, BigDecimal.ONE.compareTo(written.getQuantity()));
        assertEquals(0, BigDecimal.ZERO.compareTo(written.getCurrentLife()));
        assertEquals(Long.valueOf(MOLD_ID), written.getMoldId());
        assertEquals("tester", written.getCreateBy());
    }

    @Test
    @DisplayName("组件：编号模具内重复被预检拦截")
    void insertComponentRejectsDuplicateCode()
    {
        ComponentFixture fixture = new ComponentFixture();
        fixture.codeCount = 1;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().insertComponent(MOLD_ID, componentDto(), "tester"));

        assertTrue(ex.getMessage().contains("组件编号在该模具内已存在"));
        assertNull(fixture.inserted);
    }

    @Test
    @DisplayName("组件：插入撞唯一键时翻译为业务异常")
    void insertComponentTranslatesDuplicateKey()
    {
        ComponentFixture fixture = new ComponentFixture();
        fixture.insertDuplicate = true;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().insertComponent(MOLD_ID, componentDto(), "tester"));

        assertTrue(ex.getMessage().contains("组件编号在该模具内已存在"));
    }

    @Test
    @DisplayName("组件：非法状态被拒")
    void insertComponentRejectsInvalidStatus()
    {
        ComponentFixture fixture = new ComponentFixture();
        MoldComponentDTO dto = componentDto();
        dto.setStatus("BROKEN");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().insertComponent(MOLD_ID, dto, "tester"));

        assertTrue(ex.getMessage().contains("NORMAL/REPLACED/DISABLED"));
    }

    @Test
    @DisplayName("组件：编辑不触碰 current_life，数量为空保留原值")
    void updateComponentKeepsCurrentLife()
    {
        ComponentFixture fixture = new ComponentFixture();
        fixture.existing = component();

        fixture.service().updateComponent(MOLD_ID, RELATION_ID, componentDto(), "tester");

        assertEquals(1, fixture.updates.size());
        AbstractWrapper<?, ?, ?> update = fixture.updates.get(0);
        assertTrue(!update.getSqlSegment().contains("current_life"), "编辑不允许写 current_life");
        assertTrue(update.getParamNameValuePairs().values().contains(BigDecimal.ONE), "数量为空时应保留原值");
        assertTrue(update.getParamNameValuePairs().values().contains("tester"));
    }

    @Test
    @DisplayName("组件：编辑改号与他行冲突时被拒")
    void updateComponentRejectsDuplicateCode()
    {
        ComponentFixture fixture = new ComponentFixture();
        fixture.existing = component();
        fixture.codeCount = 1;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().updateComponent(MOLD_ID, RELATION_ID, componentDto(), "tester"));

        assertTrue(ex.getMessage().contains("组件编号在该模具内已存在"));
    }

    @Test
    @DisplayName("组件：删除 0 行时报业务异常")
    void deleteComponentRejectsMissingRow()
    {
        ComponentFixture fixture = new ComponentFixture();
        fixture.deleteRows = 0;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().deleteComponent(MOLD_ID, RELATION_ID));

        assertTrue(ex.getMessage().contains("组件不存在或已删除"));
    }

    // ------------------------------------------------------------------
    // 附件
    // ------------------------------------------------------------------

    @Test
    @DisplayName("附件：服务端写入创建人与创建时间，分类可空")
    void insertFileWritesServerAuditFields()
    {
        FileFixture fixture = new FileFixture();

        fixture.service().insertFile(MOLD_ID, fileDto(), "tester");

        MoldFile written = fixture.inserted;
        assertNotNull(written);
        assertEquals(Long.valueOf(MOLD_ID), written.getMoldId());
        assertEquals("tester", written.getCreateBy());
        assertNotNull(written.getCreateTime());
        assertNull(written.getFileCategory());
        assertEquals("图纸.pdf", written.getFileName());
        assertEquals("/profile/upload/2026/12/05/drawing.pdf", written.getFileUrl());
    }

    @Test
    @DisplayName("附件：非法分类被拒")
    void insertFileRejectsInvalidCategory()
    {
        FileFixture fixture = new FileFixture();
        MoldFileDTO dto = fileDto();
        dto.setFileCategory("VIDEO");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().insertFile(MOLD_ID, dto, "tester"));

        assertTrue(ex.getMessage().contains("DRAWING/PHOTO/MANUAL/OTHER"));
    }

    @Test
    @DisplayName("附件：删除 0 行时报业务异常")
    void deleteFileRejectsMissingRow()
    {
        FileFixture fixture = new FileFixture();
        fixture.deleteRows = 0;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().deleteFile(MOLD_ID, RELATION_ID));

        assertTrue(ex.getMessage().contains("附件不存在或已删除"));
    }

    // ------------------------------------------------------------------
    // 数据与替身
    // ------------------------------------------------------------------

    private static MoldProductDTO productDto()
    {
        MoldProductDTO dto = new MoldProductDTO();
        dto.setMaterialId(MATERIAL_ID);
        dto.setBomId(BOM_ID);
        dto.setIsDefault(0);
        dto.setEnabled(1);
        dto.setEffectiveDate(LocalDate.of(2026, 12, 1));
        dto.setExpiryDate(LocalDate.of(2027, 12, 1));
        return dto;
    }

    private static MoldComponentDTO componentDto()
    {
        MoldComponentDTO dto = new MoldComponentDTO();
        dto.setComponentCode("C-001");
        dto.setComponentName("模仁");
        return dto;
    }

    private static MoldFileDTO fileDto()
    {
        MoldFileDTO dto = new MoldFileDTO();
        dto.setFileName(" 图纸.pdf ");
        dto.setFileUrl(" /profile/upload/2026/12/05/drawing.pdf ");
        dto.setFileType("pdf");
        dto.setFileSize(1024L);
        return dto;
    }

    private static Mold mold()
    {
        Mold mold = new Mold();
        mold.setId(MOLD_ID);
        return mold;
    }

    private static Material material()
    {
        Material material = new Material();
        material.setId(MATERIAL_ID);
        return material;
    }

    private static MaterialBom bom(Long parentMaterialId)
    {
        MaterialBom bom = new MaterialBom();
        bom.setId(BOM_ID);
        bom.setBomNo("BOM-001");
        bom.setParentMaterialId(parentMaterialId);
        return bom;
    }

    private static MoldProduct product(int isDefault)
    {
        MoldProduct product = new MoldProduct();
        product.setId(RELATION_ID);
        product.setMoldId(MOLD_ID);
        product.setMaterialId(MATERIAL_ID);
        product.setBomId(BOM_ID);
        product.setIsDefault(isDefault);
        product.setEnabled(1);
        return product;
    }

    private static MoldComponent component()
    {
        MoldComponent component = new MoldComponent();
        component.setId(RELATION_ID);
        component.setMoldId(MOLD_ID);
        component.setComponentCode("C-001");
        component.setComponentName("模仁");
        component.setQuantity(BigDecimal.ONE);
        component.setCurrentLife(new BigDecimal("5"));
        component.setStatus("NORMAL");
        return component;
    }

    private static final class ProductFixture
    {
        Mold mold = mold();
        Material material = material();
        MaterialBom bom = bom(MATERIAL_ID);
        long defaultCount;
        long combinationCount;
        MoldProduct existing;
        int updateRows = 1;
        boolean insertDuplicate;
        MoldProduct inserted;
        final List<AbstractWrapper<?, ?, ?>> updates = new ArrayList<>();
        final List<String> querySegments = new ArrayList<>();

        MoldProductServiceImpl service()
        {
            MoldProductServiceImpl service = new MoldProductServiceImpl();
            inject(service, "moldMapper", proxy(MoldMapper.class, (methodName, args) -> {
                if ("selectByIdForUpdate".equals(methodName))
                {
                    return mold;
                }
                throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
            }));
            inject(service, "materialMapper", proxy(MaterialMapper.class, (methodName, args) -> {
                if ("selectById".equals(methodName))
                {
                    return material;
                }
                throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
            }));
            inject(service, "materialBomMapper", proxy(MaterialBomMapper.class, (methodName, args) -> {
                if ("selectById".equals(methodName))
                {
                    return bom;
                }
                throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
            }));
            inject(service, "moldProductMapper", proxy(MoldProductMapper.class, (methodName, args) -> {
                switch (methodName)
                {
                    case "selectCount":
                    {
                        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) args[0];
                        String segment = wrapper.getSqlSegment();
                        querySegments.add(segment);
                        return segment.contains("material_id") ? combinationCount : defaultCount;
                    }
                    case "selectById":
                        return existing;
                    case "insert":
                        if (insertDuplicate)
                        {
                            throw new DuplicateKeyException("uk_mold_material_bom");
                        }
                        MoldProduct row = (MoldProduct) args[0];
                        row.setId(RELATION_ID);
                        inserted = row;
                        return 1;
                    case "update":
                        updates.add((AbstractWrapper<?, ?, ?>) args[1]);
                        return updateRows;
                    default:
                        throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
                }
            }));
            return service;
        }
    }

    private static final class ComponentFixture
    {
        Mold mold = mold();
        Material material = material();
        long codeCount;
        MoldComponent existing;
        int updateRows = 1;
        int deleteRows = 1;
        boolean insertDuplicate;
        MoldComponent inserted;
        final List<AbstractWrapper<?, ?, ?>> updates = new ArrayList<>();

        MoldComponentServiceImpl service()
        {
            MoldComponentServiceImpl service = new MoldComponentServiceImpl();
            inject(service, "moldMapper", proxy(MoldMapper.class, (methodName, args) -> {
                if ("selectByIdForUpdate".equals(methodName))
                {
                    return mold;
                }
                throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
            }));
            inject(service, "materialMapper", proxy(MaterialMapper.class, (methodName, args) -> {
                if ("selectById".equals(methodName))
                {
                    return material;
                }
                throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
            }));
            inject(service, "moldComponentMapper", proxy(MoldComponentMapper.class, (methodName, args) -> {
                switch (methodName)
                {
                    case "selectCount":
                        return codeCount;
                    case "selectById":
                        return existing;
                    case "insert":
                        if (insertDuplicate)
                        {
                            throw new DuplicateKeyException("uk_mold_component");
                        }
                        MoldComponent row = (MoldComponent) args[0];
                        row.setId(RELATION_ID);
                        inserted = row;
                        return 1;
                    case "update":
                        updates.add((AbstractWrapper<?, ?, ?>) args[1]);
                        return updateRows;
                    case "delete":
                        return deleteRows;
                    default:
                        throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
                }
            }));
            return service;
        }
    }

    private static final class FileFixture
    {
        Mold mold = mold();
        int deleteRows = 1;
        MoldFile inserted;

        MoldFileServiceImpl service()
        {
            MoldFileServiceImpl service = new MoldFileServiceImpl();
            inject(service, "moldMapper", proxy(MoldMapper.class, (methodName, args) -> {
                if ("selectByIdForUpdate".equals(methodName))
                {
                    return mold;
                }
                throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
            }));
            inject(service, "moldFileMapper", proxy(MoldFileMapper.class, (methodName, args) -> {
                switch (methodName)
                {
                    case "insert":
                        MoldFile row = (MoldFile) args[0];
                        row.setId(RELATION_ID);
                        inserted = row;
                        return 1;
                    case "delete":
                        return deleteRows;
                    default:
                        throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
                }
            }));
            return service;
        }
    }

    private static void inject(Object target, String fieldName, Object value)
    {
        try
        {
            Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException("注入替身失败: " + fieldName, e);
        }
    }

    @FunctionalInterface
    private interface FakeHandler
    {
        Object invoke(String methodName, Object[] args) throws Exception;
    }

    private static <T> T proxy(Class<T> type, FakeHandler handler)
    {
        InvocationHandler invocationHandler = (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class)
            {
                switch (method.getName())
                {
                    case "toString":
                        return type.getSimpleName() + "替身";
                    case "hashCode":
                        return System.identityHashCode(proxy);
                    case "equals":
                        return proxy == args[0];
                    default:
                        throw new UnsupportedOperationException(method.getName());
                }
            }
            return handler.invoke(method.getName(), args == null ? new Object[0] : args);
        };
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, invocationHandler));
    }
}
