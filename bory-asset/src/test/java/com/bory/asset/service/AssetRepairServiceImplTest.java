package com.bory.asset.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.domain.AssetRepairRecord;
import com.bory.asset.domain.dto.AssetRepairCompleteDTO;
import com.bory.asset.domain.dto.AssetRepairCreateDTO;
import com.bory.asset.domain.vo.AssetRepairCostVO;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.mapper.AssetRepairPartMapper;
import com.bory.asset.mapper.AssetRepairRecordMapper;
import com.bory.asset.service.impl.AssetRepairServiceImpl;
import com.bory.asset.support.AssetTestSupport;
import com.bory.common.exception.ServiceException;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AssetRepairServiceImplTest
{
    private static final AtomicReference<AssetRepairRecord> REPAIR_INSERTED = new AtomicReference<>();

    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetInfo.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetRepairRecord.class);
    }

    @Test
    @DisplayName("手工报修：新建 PENDING 工单并把资产置 REPAIRING")
    void createRepairCreatesPendingAndMarksAsset()
    {
        AssetInfo asset = asset("IN_USE", 9001L);
        AtomicReference<LambdaUpdateWrapper<AssetInfo>> assetUpdate = new AtomicReference<>();
        AssetRepairServiceImpl service = service(asset, null, List.of(), new AtomicReference<>(), assetUpdate);

        Long id = service.createRepair(createDto());

        assertEquals(9L, id.longValue());
        assertEquals("REP-20261202-0001", REPAIR_INSERTED.get().getRepairNo());
        assertEquals("MANUAL", REPAIR_INSERTED.get().getSourceType());
        assertEquals("PENDING", REPAIR_INSERTED.get().getRepairStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(REPAIR_INSERTED.get().getRepairCost()));
        assertEquals("REPAIRING", asset.getAssetStatus());
        String sets = assetUpdate.get().getSqlSet();
        assertTrue(hasSet(sets, "asset_status"));
        assertTrue(hasSet(sets, "update_by"));
        assertTrue(hasSet(sets, "update_by_name"));
        assertTrue(hasSet(sets, "update_time"));
    }

    @Test
    @DisplayName("存在未完结工单时重复报修被拒绝")
    void duplicateRepairRejected()
    {
        AssetRepairServiceImpl service = service(asset("REPAIRING", 9001L), null,
                List.of(repair("PENDING")), new AtomicReference<>(), new AtomicReference<>());
        ServiceException ex = assertThrows(ServiceException.class, () -> service.createRepair(createDto()));
        assertEquals("该资产存在未完结维修单，请先完结", ex.getMessage());
    }

    @Test
    @DisplayName("完结：工单 COMPLETED；资产按保管人恢复 IN_USE / IDLE")
    void completeRestoresStatus()
    {
        AssetInfo withCustodian = asset("REPAIRING", 9001L);
        AssetRepairRecord repairing = repair("REPAIRING");
        AtomicReference<LambdaUpdateWrapper<AssetRepairRecord>> repairUpdate = new AtomicReference<>();
        AssetRepairServiceImpl service = service(withCustodian, repairing, List.of(), repairUpdate,
                new AtomicReference<>());

        service.completeRepair(completeDto());

        assertEquals("COMPLETED", repairing.getRepairStatus());
        assertEquals("李工", repairing.getRepairPersonName());
        assertNotNull(repairing.getCompletedTime());
        String repairSets = repairUpdate.get().getSqlSet();
        assertTrue(hasSet(repairSets, "repair_status"));
        assertTrue(hasSet(repairSets, "repair_person_name"));
        assertTrue(hasSet(repairSets, "repair_cost"));
        assertTrue(hasSet(repairSets, "solution_desc"));
        assertTrue(hasSet(repairSets, "completed_time"));
        assertEquals("IN_USE", withCustodian.getAssetStatus());

        AssetInfo withoutCustodian = asset("REPAIRING", null);
        service(withoutCustodian, repair("PENDING"), List.of(), new AtomicReference<>(), new AtomicReference<>())
                .completeRepair(completeDto());
        assertEquals("IDLE", withoutCustodian.getAssetStatus());
    }

    @Test
    @DisplayName("无法修复：工单变 UNREPAIRABLE，资产保持 REPAIRING")
    void unrepairableKeepsRepairing()
    {
        AssetInfo asset = asset("REPAIRING", 9001L);
        AssetRepairRecord repairing = repair("REPAIRING");
        AssetRepairServiceImpl service = service(asset, repairing, List.of(), new AtomicReference<>(),
                new AtomicReference<>());

        service.markUnrepairable(9L, "主轴断裂无法修复");

        assertEquals("UNREPAIRABLE", repairing.getRepairStatus());
        assertEquals("主轴断裂无法修复", repairing.getSolutionDesc());
        assertNotNull(repairing.getCompletedTime());
        assertEquals("REPAIRING", asset.getAssetStatus());
    }

    @Test
    @DisplayName("仅 PENDING 工单可以开始维修")
    void startRepairOnlyFromPending()
    {
        AssetRepairServiceImpl service = service(asset("REPAIRING", 9001L), repair("REPAIRING"), List.of(),
                new AtomicReference<>(), new AtomicReference<>());
        ServiceException ex = assertThrows(ServiceException.class, () -> service.startRepair(9L));
        assertEquals("仅待维修工单可以开始维修", ex.getMessage());
    }

    @Test
    @DisplayName("完结：repair_cost = other_cost + 已过账备件成本快照（金额舍入 2 位）")
    void completeMergesOtherCostAndPartCost()
    {
        AssetRepairRecord repairing = repair("REPAIRING");
        AtomicReference<LambdaUpdateWrapper<AssetRepairRecord>> repairUpdate = new AtomicReference<>();
        AssetRepairServiceImpl service = service(asset("REPAIRING", 9001L), repairing, List.of(), repairUpdate,
                new AtomicReference<>(), new BigDecimal("1200.505"), BigDecimal.ZERO);

        service.completeRepair(completeDto());

        // 6 位成本 HALF_UP 到分：1200.505 → 1200.51；otherCost 500.005 → 500.01
        assertEquals(0, new BigDecimal("1700.52").compareTo(repairing.getRepairCost()));
        assertEquals(0, new BigDecimal("500.01").compareTo(repairing.getOtherCost()));
        String sets = repairUpdate.get().getSqlSet();
        assertTrue(hasSet(sets, "repair_cost"));
        assertTrue(hasSet(sets, "other_cost"));
    }

    @Test
    @DisplayName("完结费用视图：partCost 由总快照反推，delta = 实时 - 快照")
    void costViewAfterComplete()
    {
        AssetRepairRecord completed = repair("COMPLETED");
        completed.setRepairCost(new BigDecimal("1700.50"));
        completed.setOtherCost(new BigDecimal("500.00"));
        AssetRepairServiceImpl service = service(asset("IN_USE", 9001L), completed, List.of(),
                new AtomicReference<>(), new AtomicReference<>(), new BigDecimal("1500.123456"), BigDecimal.ZERO);

        AssetRepairCostVO vo = service.selectRepairCost(9L);

        assertEquals("COMPLETED", vo.getRepairStatus());
        assertEquals(0, new BigDecimal("500.00").compareTo(vo.getOtherCost()));
        assertEquals(0, new BigDecimal("1200.50").compareTo(vo.getPartCost()));
        assertEquals(0, new BigDecimal("1700.50").compareTo(vo.getTotalCost()));
        // 6 位实时值同样 HALF_UP 到分，delta 不会出现分以下假差异
        assertEquals(0, new BigDecimal("1500.12").compareTo(vo.getCurrentPartCost()));
        assertEquals(0, new BigDecimal("299.62").compareTo(vo.getDelta()));
    }

    @Test
    @DisplayName("未完结费用视图：快照三字段为 null，实时值照给")
    void costViewBeforeComplete()
    {
        AssetRepairRecord repairing = repair("REPAIRING");
        AssetRepairServiceImpl service = service(asset("REPAIRING", 9001L), repairing, List.of(),
                new AtomicReference<>(), new AtomicReference<>(), new BigDecimal("300.00"), BigDecimal.ZERO);

        AssetRepairCostVO vo = service.selectRepairCost(9L);

        assertEquals("REPAIRING", vo.getRepairStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(vo.getOtherCost()));
        assertEquals(0, new BigDecimal("300.00").compareTo(vo.getCurrentPartCost()));
        assertNull(vo.getPartCost());
        assertNull(vo.getTotalCost());
        assertNull(vo.getDelta());
    }

    @Test
    @DisplayName("完结视图：脏数据 other_cost > repair_cost 时 partCost 不为负")
    void costViewClampsNegativePartCost()
    {
        AssetRepairRecord completed = repair("COMPLETED");
        completed.setRepairCost(new BigDecimal("100.00"));
        completed.setOtherCost(new BigDecimal("500.00"));
        AssetRepairServiceImpl service = service(asset("IN_USE", 9001L), completed, List.of(),
                new AtomicReference<>(), new AtomicReference<>(), new BigDecimal("300.00"), BigDecimal.ZERO);

        AssetRepairCostVO vo = service.selectRepairCost(9L);

        assertEquals(0, BigDecimal.ZERO.compareTo(vo.getPartCost()));
        assertEquals(0, new BigDecimal("300.00").compareTo(vo.getDelta()));
    }

    @Test
    @DisplayName("单台设备备件成本：转发 sumPostedCostByAsset（不是 ByRepair）")
    void assetPartCostForwardsToMapper()
    {
        AssetRepairServiceImpl service = service(asset("IN_USE", 9001L), repair("COMPLETED"), List.of(),
                new AtomicReference<>(), new AtomicReference<>(), BigDecimal.ZERO, new BigDecimal("880.123456"));
        // 6 位实时值同样 HALF_UP 到分
        assertEquals(0, new BigDecimal("880.12").compareTo(service.selectAssetPartCost(1L)));
    }

    private static AssetRepairCreateDTO createDto()
    {
        AssetRepairCreateDTO dto = new AssetRepairCreateDTO();
        dto.setAssetId(1L);
        dto.setFaultDesc("无法启动");
        return dto;
    }

    private static AssetRepairCompleteDTO completeDto()
    {
        AssetRepairCompleteDTO dto = new AssetRepairCompleteDTO();
        dto.setId(9L);
        dto.setRepairPersonName("李工");
        dto.setOtherCost(new BigDecimal("500.005"));
        dto.setSolutionDesc("更换继电器");
        return dto;
    }

    private static AssetInfo asset(String status, Long custodianId)
    {
        AssetInfo asset = new AssetInfo();
        asset.setId(1L);
        asset.setCompanyId(1L);
        asset.setAssetCode("AST-0001");
        asset.setAssetName("注塑机");
        asset.setAssetStatus(status);
        asset.setCustodianId(custodianId);
        return asset;
    }

    private static AssetRepairRecord repair(String status)
    {
        AssetRepairRecord repair = new AssetRepairRecord();
        repair.setId(9L);
        repair.setCompanyId(1L);
        repair.setAssetId(1L);
        repair.setRepairNo("REP-0009");
        repair.setRepairStatus(status);
        repair.setFaultDesc("无法启动");
        return repair;
    }

    /** 5 参重载：不需要备件成本时按 0 处理 */
    private static AssetRepairServiceImpl service(AssetInfo asset, AssetRepairRecord current,
            List<AssetRepairRecord> open, AtomicReference<LambdaUpdateWrapper<AssetRepairRecord>> repairUpdate,
            AtomicReference<LambdaUpdateWrapper<AssetInfo>> assetUpdate)
    {
        return service(asset, current, open, repairUpdate, assetUpdate, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    private static AssetRepairServiceImpl service(AssetInfo asset, AssetRepairRecord current,
            List<AssetRepairRecord> open, AtomicReference<LambdaUpdateWrapper<AssetRepairRecord>> repairUpdate,
            AtomicReference<LambdaUpdateWrapper<AssetInfo>> assetUpdate, BigDecimal postedRepairCost,
            BigDecimal postedAssetCost)
    {
        AssetRepairServiceImpl service = new AssetRepairServiceImpl();
        AssetTestSupport.inject(service, AssetRepairServiceImpl.class, "assetInfoMapper",
                AssetTestSupport.proxy(AssetInfoMapper.class, (m, a) -> {
                    switch (m)
                    {
                        case "selectByIdForUpdate":
                            return asset;
                        case "update":
                            @SuppressWarnings("unchecked")
                            LambdaUpdateWrapper<AssetInfo> wrapper = (LambdaUpdateWrapper<AssetInfo>) a[1];
                            assetUpdate.set(wrapper);
                            return 1;
                        default:
                            throw new UnsupportedOperationException(m);
                    }
                }));
        AssetTestSupport.inject(service, AssetRepairServiceImpl.class, "repairMapper",
                AssetTestSupport.proxy(AssetRepairRecordMapper.class, (m, a) -> {
                    switch (m)
                    {
                        case "selectList":
                            return open;
                        case "selectByIdForUpdate":
                            return current;
                        case "selectOne":
                            // selectRepairDetail 走 selectOne（不过滤 del_flag）
                            return current;
                        case "insert":
                            REPAIR_INSERTED.set((AssetRepairRecord) a[0]);
                            ((AssetRepairRecord) a[0]).setId(9L);
                            return 1;
                        case "update":
                            @SuppressWarnings("unchecked")
                            LambdaUpdateWrapper<AssetRepairRecord> wrapper =
                                    (LambdaUpdateWrapper<AssetRepairRecord>) a[1];
                            repairUpdate.set(wrapper);
                            return 1;
                        default:
                            throw new UnsupportedOperationException(m);
                    }
                }));
        AssetTestSupport.inject(service, AssetRepairServiceImpl.class, "partMapper",
                AssetTestSupport.proxy(AssetRepairPartMapper.class, (m, a) -> {
                    switch (m)
                    {
                        // 两个方法返回不同值：实现若把 ByAsset 误转发到 ByRepair，用例会失败
                        case "sumPostedCostByRepair":
                            return postedRepairCost;
                        case "sumPostedCostByAsset":
                            return postedAssetCost;
                        default:
                            throw new UnsupportedOperationException(m);
                    }
                }));
        AssetTestSupport.inject(service, AssetRepairServiceImpl.class, "businessCodeService",
                AssetTestSupport.proxy(IBusinessCodeService.class, (m, a) -> "REP-20261202-0001"));
        return service;
    }

    /** "column=#{...}" 形式的 set 片段按列名前缀匹配（逗号前导避免 update_by 误匹配 update_by_name） */
    private static boolean hasSet(String sqlSet, String column)
    {
        return sqlSet != null && ("," + sqlSet).contains("," + column + "=");
    }
}
