package com.bory.material.service.impl;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.exception.ServiceException;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialCategory;
import com.bory.material.domain.dto.MaterialCategoryAssignDTO;
import com.bory.material.domain.dto.MaterialCategoryNodeDTO;
import com.bory.material.domain.vo.MaterialCategoryTreeVO;
import com.bory.material.domain.vo.MaterialUncategorizedStatsVO;
import com.bory.material.mapper.MaterialCategoryMapper;
import com.bory.material.mapper.MaterialMapper;
import com.bory.system.mapper.SysDictDataMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Q055 / BORY-12-0128 物料分类层级承载与未分类治理守卫：
 * 节点键必须是字典 erp_material_category 启用项；禁自挂、禁移入自身子孙、父级停用禁入、
 * 深度封顶 4 级；有子节点禁止移除层级；批量归类目标不允许未分类、物料必须存在；
 * 树读取端零层级时按平铺根节点出全集，rollup 汇总子树物料数，未分类只走统计口径。
 */
class MaterialCategoryServiceImplGuardTest
{
    private MaterialCategoryMapper categoryMapper;

    private MaterialMapper materialMapper;

    private SysDictDataMapper dictDataMapper;

    private MaterialCategoryServiceImpl service;

    @BeforeEach
    void setUp()
    {
        // LambdaQueryWrapper 的列名解析依赖表元数据（对齐 Q054 属性守卫测试惯例）
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, MaterialCategory.class);
        TableInfoHelper.initTableInfo(assistant, Material.class);
        categoryMapper = mock(MaterialCategoryMapper.class);
        materialMapper = mock(MaterialMapper.class);
        dictDataMapper = mock(SysDictDataMapper.class);
        service = new MaterialCategoryServiceImpl();
        inject("categoryMapper", categoryMapper);
        inject("materialMapper", materialMapper);
        inject("dictDataMapper", dictDataMapper);
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = MaterialCategoryServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private SysDictData dict(long code, String type, String status)
    {
        SysDictData data = new SysDictData();
        data.setDictCode(code);
        data.setDictType(type);
        data.setStatus(status);
        data.setDictLabel("分类" + code);
        data.setDictValue("C" + code);
        return data;
    }

    private MaterialCategory node(long dictCode, long parentId, String path, int level, String status)
    {
        MaterialCategory node = new MaterialCategory();
        node.setId(900000L + dictCode);
        node.setDictCode(dictCode);
        node.setParentId(parentId);
        node.setNodePath(path);
        node.setNodeLevel(level);
        node.setSortOrder(0);
        node.setStatus(status);
        return node;
    }

    /** 层级行全量索引由服务层一次 selectList 取回，测试按节点集合直接桩定 */
    private void stubNodes(MaterialCategory... nodes)
    {
        when(categoryMapper.selectList(any())).thenReturn(List.of(nodes));
    }

    private Map<String, Object> countRow(Object categoryId, long cnt)
    {
        Map<String, Object> row = new HashMap<>();
        row.put("categoryId", categoryId);
        row.put("cnt", cnt);
        return row;
    }

    // ---------- 层级维护写守卫 ----------

    @Test
    void saveNodeRejectsUnknownDictCategory()
    {
        when(dictDataMapper.selectDictDataById(7L)).thenReturn(null);
        MaterialCategoryNodeDTO dto = new MaterialCategoryNodeDTO();
        dto.setDictCode(7L);
        ServiceException e = assertThrows(ServiceException.class, () -> service.saveCategoryNode(dto));
        assertTrue(e.getMessage().contains("物料分类不存在或已停用"));
        verify(categoryMapper, never()).insert(any(MaterialCategory.class));
    }

    @Test
    void saveNodeRejectsWrongDictTypeOrDisabled()
    {
        when(dictDataMapper.selectDictDataById(7L))
                .thenReturn(dict(7L, "erp_material_unit", "0"));
        MaterialCategoryNodeDTO dto = new MaterialCategoryNodeDTO();
        dto.setDictCode(7L);
        assertThrows(ServiceException.class, () -> service.saveCategoryNode(dto));

        when(dictDataMapper.selectDictDataById(8L)).thenReturn(dict(8L, "erp_material_category", "1"));
        dto.setDictCode(8L);
        assertThrows(ServiceException.class, () -> service.saveCategoryNode(dto));
    }

    @Test
    void saveNodeRejectsSelfParent()
    {
        when(dictDataMapper.selectDictDataById(5L)).thenReturn(dict(5L, "erp_material_category", "0"));
        MaterialCategoryNodeDTO dto = new MaterialCategoryNodeDTO();
        dto.setDictCode(5L);
        dto.setParentDictCode(5L);
        ServiceException e = assertThrows(ServiceException.class, () -> service.saveCategoryNode(dto));
        assertTrue(e.getMessage().contains("自身"));
    }

    @Test
    void saveNodeRejectsMoveUnderOwnDescendant()
    {
        when(dictDataMapper.selectDictDataById(5L)).thenReturn(dict(5L, "erp_material_category", "0"));
        when(dictDataMapper.selectDictDataById(12L)).thenReturn(dict(12L, "erp_material_category", "0"));
        stubNodes(node(5L, 0L, "/0/5/", 1, "0"), node(12L, 5L, "/0/5/12/", 2, "0"));

        MaterialCategoryNodeDTO dto = new MaterialCategoryNodeDTO();
        dto.setDictCode(5L);
        dto.setParentDictCode(12L);
        ServiceException e = assertThrows(ServiceException.class, () -> service.saveCategoryNode(dto));
        assertTrue(e.getMessage().contains("子孙"));
        verify(categoryMapper, never()).updateById(any(MaterialCategory.class));
    }

    @Test
    void saveNodeRejectsDisabledParent()
    {
        when(dictDataMapper.selectDictDataById(5L)).thenReturn(dict(5L, "erp_material_category", "0"));
        when(dictDataMapper.selectDictDataById(9L)).thenReturn(dict(9L, "erp_material_category", "0"));
        stubNodes(node(9L, 0L, "/0/9/", 1, "1"));

        MaterialCategoryNodeDTO dto = new MaterialCategoryNodeDTO();
        dto.setDictCode(5L);
        dto.setParentDictCode(9L);
        ServiceException e = assertThrows(ServiceException.class, () -> service.saveCategoryNode(dto));
        assertTrue(e.getMessage().contains("停用"));
    }

    @Test
    void saveNodeRejectsExceedingMaxLevel()
    {
        when(dictDataMapper.selectDictDataById(5L)).thenReturn(dict(5L, "erp_material_category", "0"));
        when(dictDataMapper.selectDictDataById(40L)).thenReturn(dict(40L, "erp_material_category", "0"));
        stubNodes(node(40L, 30L, "/0/10/20/30/40/", 4, "0"));

        MaterialCategoryNodeDTO dto = new MaterialCategoryNodeDTO();
        dto.setDictCode(5L);
        dto.setParentDictCode(40L);
        ServiceException e = assertThrows(ServiceException.class, () -> service.saveCategoryNode(dto));
        assertTrue(e.getMessage().contains("4"));
        verify(categoryMapper, never()).insert(any(MaterialCategory.class));
    }

    @Test
    void saveNodeInsertsRootWhenNoParent()
    {
        when(dictDataMapper.selectDictDataById(5L)).thenReturn(dict(5L, "erp_material_category", "0"));
        stubNodes();
        when(categoryMapper.insert(any(MaterialCategory.class))).thenAnswer(invocation ->
        {
            MaterialCategory entity = invocation.getArgument(0);
            entity.setId(123L);
            return 1;
        });

        MaterialCategoryNodeDTO dto = new MaterialCategoryNodeDTO();
        dto.setDictCode(5L);
        assertEquals(123L, service.saveCategoryNode(dto));

        ArgumentCaptor<MaterialCategory> captor = ArgumentCaptor.forClass(MaterialCategory.class);
        verify(categoryMapper).insert(captor.capture());
        MaterialCategory saved = captor.getValue();
        assertEquals(5L, saved.getDictCode());
        assertEquals(0L, saved.getParentId());
        assertEquals("/0/5/", saved.getNodePath());
        assertEquals(1, saved.getNodeLevel());
        assertEquals("0", saved.getStatus());
    }

    @Test
    void saveNodeMoveRecomputesDescendantPaths()
    {
        when(dictDataMapper.selectDictDataById(5L)).thenReturn(dict(5L, "erp_material_category", "0"));
        when(dictDataMapper.selectDictDataById(9L)).thenReturn(dict(9L, "erp_material_category", "0"));
        // 子树最大深度 2（移动后 3，未越界 4）
        stubNodes(node(5L, 0L, "/0/5/", 1, "0"),
                node(12L, 5L, "/0/5/12/", 2, "0"),
                node(9L, 0L, "/0/9/", 1, "0"));

        MaterialCategoryNodeDTO dto = new MaterialCategoryNodeDTO();
        dto.setDictCode(5L);
        dto.setParentDictCode(9L);
        service.saveCategoryNode(dto);

        verify(categoryMapper).updateById(any(MaterialCategory.class));
        verify(categoryMapper).updateDescendantPaths("/0/5/", "/0/9/5/", 1, 5L);
    }

    // ---------- 层级移除 ----------

    @Test
    void removeNodeRejectsWhenMissingOrHasChildren()
    {
        stubNodes();
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.removeCategoryNode(5L));
        assertTrue(missing.getMessage().contains("尚未配置层级"));

        stubNodes(node(5L, 0L, "/0/5/", 1, "0"), node(12L, 5L, "/0/5/12/", 2, "0"));
        ServiceException withChildren = assertThrows(ServiceException.class,
                () -> service.removeCategoryNode(5L));
        assertTrue(withChildren.getMessage().contains("子分类"));
        verify(categoryMapper, never()).deleteById(anyLong());
    }

    @Test
    void removeNodeDeletesLeafHierarchyRow()
    {
        stubNodes(node(5L, 0L, "/0/5/", 1, "0"));
        when(categoryMapper.deleteById(900005L)).thenReturn(1);
        assertEquals(1, service.removeCategoryNode(5L));
    }

    // ---------- 未分类治理：批量归类 ----------

    @Test
    void assignRejectsUncategorizedTargetAndInvalidDict()
    {
        MaterialCategoryAssignDTO dto = new MaterialCategoryAssignDTO();
        dto.setMaterialIds(List.of(1L));
        dto.setCategoryId(0L);
        ServiceException e = assertThrows(ServiceException.class, () -> service.assignMaterials(dto));
        assertTrue(e.getMessage().contains("不能为未分类"));

        dto.setCategoryId(7L);
        when(dictDataMapper.selectDictDataById(7L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.assignMaterials(dto));
        verify(materialMapper, never()).updateById(any(Material.class));
    }

    @Test
    void assignRejectsMissingMaterials()
    {
        when(dictDataMapper.selectDictDataById(7L)).thenReturn(dict(7L, "erp_material_category", "0"));
        when(materialMapper.selectByIds(any())).thenReturn(List.of());
        MaterialCategoryAssignDTO dto = new MaterialCategoryAssignDTO();
        dto.setMaterialIds(List.of(1L, 2L));
        dto.setCategoryId(7L);
        ServiceException e = assertThrows(ServiceException.class, () -> service.assignMaterials(dto));
        assertTrue(e.getMessage().contains("1"));
        assertTrue(e.getMessage().contains("2"));
    }

    @Test
    void assignUpdatesCategoryAndAuditorForAllMaterials()
    {
        when(dictDataMapper.selectDictDataById(7L)).thenReturn(dict(7L, "erp_material_category", "0"));
        Material m1 = new Material();
        m1.setId(1L);
        m1.setCategoryId(0L);
        Material m2 = new Material();
        m2.setId(2L);
        m2.setCategoryId(3L);
        when(materialMapper.selectByIds(any())).thenReturn(List.of(m1, m2));

        MaterialCategoryAssignDTO dto = new MaterialCategoryAssignDTO();
        dto.setMaterialIds(List.of(1L, 2L, 1L));
        dto.setCategoryId(7L);
        assertEquals(2, service.assignMaterials(dto));

        ArgumentCaptor<Material> captor = ArgumentCaptor.forClass(Material.class);
        verify(materialMapper, times(2)).updateById(captor.capture());
        for (Material updated : captor.getAllValues())
        {
            assertEquals(7L, updated.getCategoryId());
            // 无登录上下文时按惯例落 SYSTEM 兜底（对齐地点档案 currentOperator）
            assertEquals("SYSTEM", updated.getUpdateBy());
        }
    }

    // ---------- 树读取与统计 ----------

    @Test
    void treeFallsBackToFlatRootsWhenNoHierarchy()
    {
        when(dictDataMapper.selectDictDataByType("erp_material_category"))
                .thenReturn(List.of(dict(1L, "erp_material_category", "0"),
                        dict(2L, "erp_material_category", "0")));
        when(categoryMapper.selectList(any())).thenReturn(List.of());
        when(materialMapper.selectMaps(any())).thenReturn(List.of());

        List<MaterialCategoryTreeVO> tree = service.selectCategoryTree();
        assertEquals(2, tree.size());
        for (MaterialCategoryTreeVO root : tree)
        {
            assertFalse(root.getStructured());
            assertEquals(1, root.getNodeLevel());
            assertEquals(0L, root.getRollupCount());
            assertTrue(root.getChildren().isEmpty());
        }
    }

    @Test
    void treeNestsAndRollsUpCounts()
    {
        when(dictDataMapper.selectDictDataByType("erp_material_category"))
                .thenReturn(List.of(dict(1L, "erp_material_category", "0"),
                        dict(2L, "erp_material_category", "0"),
                        dict(3L, "erp_material_category", "0")));
        when(categoryMapper.selectList(any())).thenReturn(List.of(
                node(1L, 0L, "/0/1/", 1, "0"),
                node(2L, 1L, "/0/1/2/", 2, "0"),
                node(3L, 2L, "/0/1/2/3/", 3, "0")));
        when(materialMapper.selectMaps(any())).thenReturn(List.of(
                countRow(1L, 2), countRow(2L, 3), countRow(3L, 5), countRow(null, 7)));

        List<MaterialCategoryTreeVO> tree = service.selectCategoryTree();
        assertEquals(1, tree.size());
        MaterialCategoryTreeVO root = tree.get(0);
        assertEquals(1L, root.getValue());
        assertTrue(root.getStructured());
        assertEquals(2L, root.getDirectCount());
        // 10 = 2 + 3 + 5，未分类 7 不进树
        assertEquals(10L, root.getRollupCount());
        MaterialCategoryTreeVO mid = root.getChildren().get(0);
        assertEquals(2L, mid.getValue());
        assertEquals(8L, mid.getRollupCount());
        assertEquals(3L, mid.getChildren().get(0).getValue());
    }

    @Test
    void statsComputesUnclassifiedShareAndHierarchyProgress()
    {
        when(dictDataMapper.selectDictDataByType("erp_material_category"))
                .thenReturn(List.of(dict(1L, "erp_material_category", "0"),
                        dict(2L, "erp_material_category", "0")));
        when(categoryMapper.selectList(any())).thenReturn(List.of());
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        // 台账口径演示：39 未分类 / 100 有效物料
        when(materialMapper.selectMaps(any())).thenReturn(List.of(
                countRow(null, 9), countRow(0L, 30), countRow(1L, 61)));

        MaterialUncategorizedStatsVO stats = service.selectUncategorizedStats();
        assertEquals(100L, stats.getTotalMaterials());
        assertEquals(39L, stats.getUnclassifiedCount());
        assertEquals(61L, stats.getCategorizedCount());
        assertEquals(39.0D, stats.getUnclassifiedPercent(), 0.001D);
        assertEquals(2L, stats.getActiveCategoryCount());
        assertEquals(0L, stats.getHierarchyNodeCount());
    }

    @Test
    void statsZeroTotalDoesNotDivide()
    {
        when(dictDataMapper.selectDictDataByType("erp_material_category")).thenReturn(List.of());
        when(categoryMapper.selectList(any())).thenReturn(List.of());
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(materialMapper.selectMaps(any())).thenReturn(List.of());

        MaterialUncategorizedStatsVO stats = service.selectUncategorizedStats();
        assertEquals(0L, stats.getTotalMaterials());
        assertEquals(0.0D, stats.getUnclassifiedPercent(), 0.0001D);
    }

    // ---------- 归类目标复用字典守卫（对齐 Q053 写侧守卫口径的联动断言） ----------

    @Test
    void assignUsesSameDictGuardAsMaterialSave()
    {
        when(dictDataMapper.selectDictDataById(7L)).thenReturn(dict(7L, "erp_material_unit", "0"));
        MaterialCategoryAssignDTO dto = new MaterialCategoryAssignDTO();
        dto.setMaterialIds(List.of(1L));
        dto.setCategoryId(7L);
        ServiceException e = assertThrows(ServiceException.class, () -> service.assignMaterials(dto));
        assertTrue(e.getMessage().contains("物料分类不合法"));
        verify(materialMapper, never()).selectByIds(any());
    }

    @Test
    void saveNodeRejectsNullAndZeroDictCode()
    {
        MaterialCategoryNodeDTO nullCode = new MaterialCategoryNodeDTO();
        assertThrows(ServiceException.class, () -> service.saveCategoryNode(nullCode));
        nullCode.setDictCode(0L);
        assertThrows(ServiceException.class, () -> service.saveCategoryNode(nullCode));
        verify(dictDataMapper, never()).selectDictDataById(eq(0L));
    }
}
