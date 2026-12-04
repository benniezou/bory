package com.bory.asset.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.asset.domain.AssetRepairPart;
import com.bory.asset.domain.AssetRepairRecord;
import com.bory.asset.domain.dto.AssetRepairPartSaveDTO;
import com.bory.asset.mapper.AssetRepairPartMapper;
import com.bory.asset.mapper.AssetRepairRecordMapper;
import com.bory.asset.service.impl.AssetRepairPartServiceImpl;
import com.bory.asset.service.impl.AssetSiteSupport;
import com.bory.asset.support.AssetTestSupport;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.exception.ServiceException;
import com.bory.inv.domain.InventoryIssue;
import com.bory.inv.domain.InventoryIssueItem;
import com.bory.inv.service.IInventoryIssueService;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.system.mapper.SysDictDataMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AssetRepairPartServiceImplTest
{
    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetRepairPart.class);
    }

    private final List<AssetRepairPart> insertedParts = new ArrayList<>();
    private final AtomicReference<InventoryIssue> createdIssue = new AtomicReference<>();
    private final AtomicReference<List<InventoryIssueItem>> appendedItems = new AtomicReference<>();
    private final AtomicReference<AssetRepairPart> updatedPart = new AtomicReference<>();
    private final AtomicLong partIdSeq = new AtomicLong(7000L);

    private AssetRepairPartServiceImpl service;
    private AssetRepairRecord repair;
    private Material material;
    private int maxLineNo;

    @Test
    @DisplayName("首次登记：建 REPAIR_PART 草稿，出库明细 sourceLineId 指向备件行")
    void firstRegisterCreatesDraft()
    {
        setUp(null);

        Long issueId = service.saveParts(50L, dto(item(600L, "2", 3L, 5L, 6L)));

        assertEquals(888L, issueId);
        assertEquals(1, insertedParts.size());
        AssetRepairPart part = insertedParts.get(0);
        assertEquals(10, part.getLineNo().intValue());
        assertEquals("M-001", part.getMaterialCode());
        assertEquals("台", part.getUnitName());
        assertEquals(888L, part.getIssueId().longValue());
        // 回填用批量 update(entity, wrapper)，审计列随行刷新（M-5）
        assertEquals(888L, updatedPart.get().getIssueId().longValue());
        assertTrue(updatedPart.get().getUpdateBy() != null);
        assertTrue(updatedPart.get().getGmtModified() != null);

        InventoryIssue created = createdIssue.get();
        assertEquals("REPAIR_PART", created.getIssueType());
        assertEquals("ASSET_REPAIR", created.getSourceDocType());
        assertEquals(50L, created.getSourceDocId().longValue());
        assertEquals("RP-0001", created.getSourceDocNo());
        assertEquals(1, created.getItems().size());
        // 关键：关联靠 sourceLineId（备件行 ID），不靠行号
        assertEquals(part.getId().longValue(), created.getItems().get(0).getSourceLineId().longValue());
        assertEquals(0, new BigDecimal("2.0000").compareTo(created.getItems().get(0).getIssueQty()));
    }

    @Test
    @DisplayName("已有草稿：新增行锁内追加进同一张草稿，不整单替换")
    void appendToExistingDraft()
    {
        InventoryIssue draft = new InventoryIssue();
        draft.setId(777L);
        draft.setIssueNo("ISSUE-777");
        draft.setWarehouseSiteId(3L);
        draft.setItems(new ArrayList<>(List.of(existingItem())));
        setUp(draft);

        Long issueId = service.saveParts(50L, dto(item(600L, "1", 3L, 5L, 6L)));

        assertEquals(777L, issueId);
        // 只追加新增行，既有行与既有行号原样保留（不整单替换，不覆盖仓管并发修改）
        assertEquals(1, appendedItems.get().size());
        assertEquals(insertedParts.get(0).getId().longValue(),
                appendedItems.get().get(0).getSourceLineId().longValue());
        assertEquals(777L, insertedParts.get(0).getIssueId().longValue());
        assertTrue(createdIssue.get() == null);
    }

    @Test
    @DisplayName("行号从工单现有最大行号继续 +10，一次登记内每行递增")
    void continueLineNumbersFromExistingMax()
    {
        setUp(null);
        maxLineNo = 20;

        service.saveParts(50L, dto(item(600L, "1", 3L, 5L, 6L), item(600L, "2", 3L, 5L, 6L)));

        assertEquals(2, insertedParts.size());
        assertEquals(30, insertedParts.get(0).getLineNo().intValue());
        assertEquals(40, insertedParts.get(1).getLineNo().intValue());
    }

    @Test
    @DisplayName("既有草稿在其它仓库时拒绝，提示先处理")
    void rejectDraftFromDifferentWarehouse()
    {
        InventoryIssue draft = new InventoryIssue();
        draft.setId(777L);
        draft.setIssueNo("ISSUE-777");
        // 草稿在分仓（4），本次登记选总仓（3）：不能把 B 仓的行追加进 A 仓的草稿
        draft.setWarehouseSiteId(4L);
        draft.setItems(new ArrayList<>(List.of(existingItem())));
        setUp(draft);

        assertEquals("该工单已有其它仓库的领料草稿：ISSUE-777，请先处理或按同一仓库登记",
                assertThrows(ServiceException.class,
                        () -> service.saveParts(50L, dto(item(600L, "1", 3L, 5L, 6L)))).getMessage());
        assertTrue(insertedParts.isEmpty());
        assertTrue(appendedItems.get() == null);
    }

    @Test
    @DisplayName("工单已完结时拒绝登记")
    void rejectCompletedRepair()
    {
        setUp(null);
        repair.setRepairStatus("COMPLETED");

        assertEquals("工单状态【COMPLETED】不允许登记备件：RP-0001",
                assertThrows(ServiceException.class,
                        () -> service.saveParts(50L, dto(item(600L, "1", 3L, 5L, 6L)))).getMessage());
        assertTrue(insertedParts.isEmpty());
    }

    @Test
    @DisplayName("库区不属于所选仓库时拒绝")
    void rejectZoneOutsideWarehouse()
    {
        setUp(null);

        // 库区 B 区（7）在分仓（4）下，本次登记选总仓（3）
        assertEquals("库区【分仓/B区】不属于【总仓】",
                assertThrows(ServiceException.class,
                        () -> service.saveParts(50L, dto(item(600L, "1", 3L, 7L, 8L)))).getMessage());
        assertTrue(insertedParts.isEmpty());
    }

    @Test
    @DisplayName("一次登记跨多个仓库时拒绝")
    void rejectMixedWarehouses()
    {
        setUp(null);
        AssetRepairPartSaveDTO dto = new AssetRepairPartSaveDTO();
        // 第二个仓库与第一个不同即触发拒绝，库区/库位根本不会走到校验
        dto.setItems(List.of(item(600L, "1", 3L, 5L, 6L), item(600L, "1", 4L, 7L, 8L)));

        assertEquals("一次登记只能选择同一个出库仓库，请分批提交",
                assertThrows(ServiceException.class, () -> service.saveParts(50L, dto)).getMessage());
    }

    @Test
    @DisplayName("物料停用时拒绝")
    void rejectDisabledMaterial()
    {
        setUp(null);
        material.setStatus("1");

        assertEquals("备件物料已停用或淘汰：M-001",
                assertThrows(ServiceException.class,
                        () -> service.saveParts(50L, dto(item(600L, "1", 3L, 5L, 6L)))).getMessage());
    }

    @Test
    @DisplayName("库位为空时拒绝：库存出库明细不接受空库位")
    void rejectMissingLocation()
    {
        setUp(null);

        assertEquals("库位不能为空",
                assertThrows(ServiceException.class,
                        () -> service.saveParts(50L, dto(item(600L, "1", 3L, 5L, null)))).getMessage());
        assertTrue(insertedParts.isEmpty());
    }

    private void setUp(InventoryIssue draft)
    {
        insertedParts.clear();
        createdIssue.set(null);
        appendedItems.set(null);
        updatedPart.set(null);
        maxLineNo = 0;
        repair = repair();
        material = materialStatic();
        AssetRepairPartServiceImpl target = new AssetRepairPartServiceImpl();
        AssetTestSupport.inject(target, AssetRepairPartServiceImpl.class, "repairMapper",
                AssetTestSupport.proxy(AssetRepairRecordMapper.class, (m, a) -> {
                    if (!"selectByIdForUpdate".equals(m))
                    {
                        throw new UnsupportedOperationException(m);
                    }
                    return repair;
                }));
        AssetTestSupport.inject(target, AssetRepairPartServiceImpl.class, "partMapper",
                AssetTestSupport.proxy(AssetRepairPartMapper.class, (m, a) -> {
                    switch (m)
                    {
                        case "maxLineNo":
                            return maxLineNo;
                        case "insert":
                            AssetRepairPart row = (AssetRepairPart) a[0];
                            row.setId(partIdSeq.incrementAndGet());
                            insertedParts.add(row);
                            return 1;
                        case "update":
                            updatedPart.set((AssetRepairPart) a[0]);
                            return 1;
                        default:
                            throw new UnsupportedOperationException(m);
                    }
                }));
        AssetTestSupport.inject(target, AssetRepairPartServiceImpl.class, "materialInfoFiller", filler());
        AssetTestSupport.inject(target, AssetRepairPartServiceImpl.class, "siteSupport", siteSupport());
        AssetTestSupport.inject(target, AssetRepairPartServiceImpl.class, "inventoryIssueService",
                AssetTestSupport.proxy(IInventoryIssueService.class, (m, a) -> {
                    switch (m)
                    {
                        case "selectDraftBySourceDoc":
                            return draft;
                        case "createIssue":
                            InventoryIssue issue = (InventoryIssue) a[0];
                            issue.setId(888L);
                            createdIssue.set(issue);
                            return 888L;
                        case "appendIssueItems":
                            @SuppressWarnings("unchecked")
                            List<InventoryIssueItem> items = (List<InventoryIssueItem>) a[1];
                            appendedItems.set(new ArrayList<>(items));
                            return null;
                        default:
                            throw new UnsupportedOperationException(m);
                    }
                }));
        service = target;
    }

    /** 替身必须返回与用例同一个 material 实例，否则「物料停用」用例改不到替身数据 */
    private MaterialInfoFiller filler()
    {
        MaterialInfoFiller filler = new MaterialInfoFiller();
        AssetTestSupport.inject(filler, MaterialInfoFiller.class, "materialMapper",
                AssetTestSupport.proxy(MaterialMapper.class, (m, a) -> {
                    if (!"selectByIds".equals(m))
                    {
                        throw new UnsupportedOperationException(m);
                    }
                    return List.of(material);
                }));
        AssetTestSupport.inject(filler, MaterialInfoFiller.class, "dictDataMapper",
                AssetTestSupport.proxy(SysDictDataMapper.class, (m, a) -> {
                    if (!"selectBatchIds".equals(m))
                    {
                        throw new UnsupportedOperationException(m);
                    }
                    return List.of(unitDict());
                }));
        return filler;
    }

    private static AssetSiteSupport siteSupport()
    {
        Map<Long, Site> sites = new HashMap<>();
        sites.put(3L, site(3L, "总仓", "/0/3/", "WAREHOUSE"));
        sites.put(4L, site(4L, "分仓", "/0/4/", "WAREHOUSE"));
        sites.put(5L, site(5L, "A区", "/0/3/5/", "ZONE"));
        sites.put(6L, site(6L, "A区-01", "/0/3/5/6/", "BIN"));
        sites.put(7L, site(7L, "B区", "/0/4/7/", "ZONE"));
        sites.put(8L, site(8L, "B区-01", "/0/4/7/8/", "BIN"));
        AssetSiteSupport support = new AssetSiteSupport();
        AssetTestSupport.inject(support, AssetSiteSupport.class, "siteMapper",
                AssetTestSupport.proxy(SiteMapper.class, (m, a) -> {
                    if (!"selectById".equals(m))
                    {
                        throw new UnsupportedOperationException(m);
                    }
                    return sites.get((Long) a[0]);
                }));
        return support;
    }

    private static AssetRepairPartSaveDTO dto(AssetRepairPartSaveDTO.Item... items)
    {
        AssetRepairPartSaveDTO dto = new AssetRepairPartSaveDTO();
        dto.setItems(List.of(items));
        return dto;
    }

    private static AssetRepairPartSaveDTO.Item item(Long materialId, String qty, Long warehouseSiteId,
            Long zoneSiteId, Long locationSiteId)
    {
        AssetRepairPartSaveDTO.Item item = new AssetRepairPartSaveDTO.Item();
        item.setMaterialId(materialId);
        item.setPlanQty(new BigDecimal(qty));
        item.setWarehouseSiteId(warehouseSiteId);
        item.setZoneSiteId(zoneSiteId);
        item.setLocationSiteId(locationSiteId);
        return item;
    }

    private static InventoryIssueItem existingItem()
    {
        InventoryIssueItem item = new InventoryIssueItem();
        item.setId(5000L);
        item.setLineNo(1);
        item.setMaterialId(601L);
        item.setIssueQty(new BigDecimal("1.0000"));
        return item;
    }

    private static AssetRepairRecord repair()
    {
        AssetRepairRecord repair = new AssetRepairRecord();
        repair.setId(50L);
        repair.setCompanyId(1L);
        repair.setRepairNo("RP-0001");
        repair.setAssetId(1L);
        repair.setAssetCode("AST-0001");
        repair.setRepairStatus("REPAIRING");
        repair.setRepairPersonName("张三");
        return repair;
    }

    private static Material materialStatic()
    {
        Material material = new Material();
        material.setId(600L);
        material.setMaterialCode("M-001");
        material.setMaterialName("轴承");
        material.setSpecModel("6204");
        material.setBaseUnitId(200L);
        material.setStatus("0");
        return material;
    }

    private static SysDictData unitDict()
    {
        SysDictData dict = new SysDictData();
        dict.setDictCode(200L);
        dict.setDictLabel("台");
        dict.setDictType("erp_material_unit");
        return dict;
    }

    private static Site site(Long id, String name, String nodePath, String usage)
    {
        Site site = new Site();
        site.setId(id);
        site.setSiteName(name);
        site.setNodePath(nodePath);
        site.setPrimaryUsage(usage);
        site.setStatus("ENABLED");
        return site;
    }
}
