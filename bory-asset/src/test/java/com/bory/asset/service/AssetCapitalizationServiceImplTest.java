package com.bory.asset.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.asset.domain.AssetCapitalization;
import com.bory.asset.domain.AssetPurchaseRelation;
import com.bory.asset.domain.dto.AssetCapitalizationConfirmDTO;
import com.bory.asset.domain.dto.AssetCapitalizationQuery;
import com.bory.asset.domain.dto.AssetCapitalizationSourceCommand;
import com.bory.asset.domain.dto.AssetInfoSaveDTO;
import com.bory.asset.domain.vo.AssetCapitalizationVO;
import com.bory.asset.mapper.AssetCapitalizationMapper;
import com.bory.asset.service.impl.AssetCapitalizationServiceImpl;
import com.bory.asset.support.AssetTestSupport;
import com.bory.common.exception.ServiceException;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

class AssetCapitalizationServiceImplTest
{
    private final List<AssetCapitalization> pool = new ArrayList<>();

    @BeforeAll
    static void initLambdaCache()
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                AssetCapitalization.class);
    }

    @BeforeEach
    void reset()
    {
        pool.clear();
        insertConflictKey = null;
        lastPageWrapper = null;
    }

    @Test
    @DisplayName("合格行入池为 PENDING，数量与快照按入参落库")
    void confirmedLinesEnterPool()
    {
        int inserted = service(line -> 0L)
                .onReceiptConfirmed(command(new BigDecimal("3.0000"), new BigDecimal("12000.0000")));
        assertEquals(1, inserted);

        assertEquals(1, pool.size());
        AssetCapitalization row = pool.get(0);
        assertEquals("PENDING", row.getCapitalStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(row.getCapitalizedQty()));
        assertEquals(0, new BigDecimal("3").compareTo(row.getQualifiedQty()));
        assertEquals(0, new BigDecimal("12000").compareTo(row.getUnitPrice()));
        assertEquals("CAP-20261204-0001", row.getCapitalizationNo());
        assertEquals("EQUIPMENT", row.getAssetCategory());
        assertEquals("台", row.getUnitName());
        assertEquals(1L, row.getCompanyId().longValue());
        assertEquals(LocalDate.of(2026, 12, 4), row.getReceiptDate());
    }

    @Test
    @DisplayName("同一收货行重复确认不产生第二条池行（幂等）")
    void duplicateReceiptItemSkipped()
    {
        AssetCapitalizationServiceImpl service = service(line -> 1L);
        int inserted = service.onReceiptConfirmed(command(new BigDecimal("3"), new BigDecimal("100")));

        assertEquals(0, inserted);
        assertTrue(pool.isEmpty());
    }

    @Test
    @DisplayName("合格数量为 0 的行不入池")
    void zeroQualifiedSkipped()
    {
        service(line -> 0L).onReceiptConfirmed(command(BigDecimal.ZERO, new BigDecimal("100")));
        assertTrue(pool.isEmpty());
    }

    @Test
    @DisplayName("作废收货：已转固拒绝，未转固物理删除池行")
    void cancelReceiptGuard()
    {
        AssetCapitalizationServiceImpl nullGuard = service(line -> 0L);
        ServiceException nullId = assertThrows(ServiceException.class, () -> nullGuard.onReceiptCancelled(null));
        assertTrue(nullId.getMessage().contains("收货单不能为空"));

        AssetCapitalizationServiceImpl service = service(line -> 0L, receiptId -> 1L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.onReceiptCancelled(9L));
        assertTrue(ex.getMessage().contains("已转固"));

        AssetCapitalizationServiceImpl clean = service(line -> 0L, receiptId -> 0L);
        clean.onReceiptCancelled(9L);
        assertTrue(verifiedDeleted);
    }

    @Test
    @DisplayName("并发撞 uk_cap_receipt_item：按重复确认忽略，返回 0 且不抛")
    void duplicateKeyOnReceiptItemTreatedAsIdempotent()
    {
        insertConflictKey = "uk_cap_receipt_item";
        int inserted = service(line -> 0L).onReceiptConfirmed(command(new BigDecimal("3"), new BigDecimal("100")));
        assertEquals(0, inserted);
        assertTrue(pool.isEmpty());
    }

    @Test
    @DisplayName("uk_cap_no 冲突不能当重复确认吞掉，必须上抛")
    void capitalizationNoConflictRethrown()
    {
        insertConflictKey = "uk_cap_no";
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(line -> 0L).onReceiptConfirmed(command(new BigDecimal("3"), new BigDecimal("100"))));
        assertTrue(ex.getMessage().contains("待转固单号冲突"));
    }

    @Test
    @DisplayName("作废守卫：锁定读含 FOR UPDATE，与转固确认串行")
    void cancelGuardUsesLockingRead()
    {
        // 守卫路径的 wrapper 断言（receipt_id/company_id/FOR UPDATE/实参 9L）在替身内执行；
        // 这里验证未转固时删除分支被调用
        AssetCapitalizationServiceImpl service = service(line -> 0L, receiptId -> 0L);
        service.onReceiptCancelled(9L);
        assertTrue(verifiedDeleted);
    }

    @Test
    @DisplayName("转固 2 台：建 2 张资产卡，池行转 PARTIAL，关联带 receiptItemId")
    void confirmTwoUnits()
    {
        AssetCapitalization pending = pendingPool(new BigDecimal("3"), BigDecimal.ZERO);
        List<AssetInfoSaveDTO> captured = new ArrayList<>();
        AssetCapitalizationServiceImpl service = confirmService(pending, captured);

        AssetCapitalizationConfirmDTO dto = confirmDto(new BigDecimal("2"));
        dto.setSerialNo("SN-COMMON");
        List<Long> ids = service.confirm(1L, dto);

        assertEquals(2, ids.size());
        assertEquals(2, captured.size());
        AssetInfoSaveDTO first = captured.get(0);
        assertEquals("CNC 加工中心-01", first.getAssetName());
        assertEquals("CNC 加工中心-02", captured.get(1).getAssetName());
        // 多台共用同一个序列号会写出重复台账：多台时序列号必须不透传
        assertNull(first.getSerialNo());
        assertEquals(0, new BigDecimal("12000").compareTo(first.getOriginalValue()));
        assertEquals("EQUIPMENT", first.getAssetCategory());
        assertNull(first.getAssetCode(), "资产编号留空交编码中心发号");
        AssetPurchaseRelation relation = first.getPurchaseRelation();
        assertEquals(7L, relation.getReceiptItemId().longValue());
        assertEquals(1L, relation.getCapitalizationId().longValue());
        assertEquals(0, new BigDecimal("12000").compareTo(relation.getUnitPrice()));
        assertEquals("PARTIAL", pending.getCapitalStatus());
        assertEquals(0, new BigDecimal("2").compareTo(pending.getCapitalizedQty()));
    }

    @Test
    @DisplayName("转固数量超过剩余可转固量时拒绝")
    void confirmOverRemainRejected()
    {
        AssetCapitalization pending = pendingPool(new BigDecimal("3"), new BigDecimal("2"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> confirmService(pending, new ArrayList<>()).confirm(1L, confirmDto(new BigDecimal("2"))));
        assertTrue(ex.getMessage().contains("剩余可转固"));
    }

    @Test
    @DisplayName("转固数量必须为正整数")
    void confirmFractionalRejected()
    {
        AssetCapitalization pending = pendingPool(new BigDecimal("3"), BigDecimal.ZERO);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> confirmService(pending, new ArrayList<>())
                        .confirm(1L, confirmDto(new BigDecimal("1.5"))));
        assertEquals("转固数量必须为正整数", ex.getMessage());
    }

    @Test
    @DisplayName("池行缺资产大类时拒绝，并提示补标识")
    void confirmWithoutCategoryRejected()
    {
        AssetCapitalization pending = pendingPool(new BigDecimal("3"), BigDecimal.ZERO);
        pending.setAssetCategory(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> confirmService(pending, new ArrayList<>()).confirm(1L, confirmDto(BigDecimal.ONE)));
        assertTrue(ex.getMessage().contains("资产大类"));
    }

    @Test
    @DisplayName("已部分转固时放弃被拒绝；未转固时置 DISCARDED")
    void discardGuard()
    {
        AssetCapitalization partial = pendingPool(new BigDecimal("3"), BigDecimal.ONE);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> confirmService(partial, new ArrayList<>()).discard(1L, "不再建卡"));
        assertTrue(ex.getMessage().contains("已部分转固"));

        AssetCapitalization fresh = pendingPool(new BigDecimal("3"), BigDecimal.ZERO);
        confirmService(fresh, new ArrayList<>()).discard(1L, "不再建卡");
        assertEquals("DISCARDED", fresh.getCapitalStatus());
        assertEquals("不再建卡", fresh.getDiscardReason());

        AssetCapitalization zeroRows = pendingPool(new BigDecimal("3"), BigDecimal.ZERO);
        ServiceException writeFail = assertThrows(ServiceException.class,
                () -> confirmService(zeroRows, new ArrayList<>(), 0).discard(1L, "不再建卡"));
        assertTrue(writeFail.getMessage().contains("回写失败"));
    }

    @Test
    @DisplayName("池行快照超过目标列宽时按 asset_info 列宽截断")
    void confirmTruncatesOverlongSnapshotFields()
    {
        AssetCapitalization pending = pendingPool(new BigDecimal("1"), BigDecimal.ZERO);
        String spec130 = "S".repeat(130);
        String unit25 = "U".repeat(25);
        pending.setSpecModel(spec130);
        pending.setUnitName(unit25);
        List<AssetInfoSaveDTO> captured = new ArrayList<>();

        confirmService(pending, captured).confirm(1L, confirmDto(BigDecimal.ONE));

        assertEquals(128, captured.get(0).getSpecModel().length());
        assertTrue(spec130.startsWith(captured.get(0).getSpecModel()));
        assertEquals(20, captured.get(0).getUnit().length());
        assertTrue(unit25.startsWith(captured.get(0).getUnit()));
    }

    @Test
    @DisplayName("单台转满：状态落 CONFIRMED，名称无序号，序列号透传")
    void confirmSingleUnitConfirmedKeepsSerialNo()
    {
        AssetCapitalization pending = pendingPool(new BigDecimal("1"), BigDecimal.ZERO);
        List<AssetInfoSaveDTO> captured = new ArrayList<>();
        AssetCapitalizationConfirmDTO dto = confirmDto(BigDecimal.ONE);
        dto.setAssetName("点焊机");
        dto.setSerialNo("SN-01");

        List<Long> ids = confirmService(pending, captured).confirm(1L, dto);

        assertEquals(1, ids.size());
        assertEquals("点焊机", captured.get(0).getAssetName());
        assertEquals("SN-01", captured.get(0).getSerialNo());
        assertEquals("CONFIRMED", pending.getCapitalStatus());
        assertEquals(0, BigDecimal.ONE.compareTo(pending.getCapitalizedQty()));
    }

    @Test
    @DisplayName("非 PENDING/PARTIAL 的池行不允许转固")
    void confirmOnDiscardedRejected()
    {
        AssetCapitalization discarded = pendingPool(new BigDecimal("3"), BigDecimal.ZERO);
        discarded.setCapitalStatus("DISCARDED");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> confirmService(discarded, new ArrayList<>()).confirm(1L, confirmDto(BigDecimal.ONE)));
        assertTrue(ex.getMessage().contains("当前状态不允许转固"));
    }

    @Test
    @DisplayName("回写 0 行必须抛错，不能静默返回资产 ID")
    void confirmWriteBackZeroRowsRejected()
    {
        AssetCapitalization pending = pendingPool(new BigDecimal("3"), BigDecimal.ZERO);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> confirmService(pending, new ArrayList<>(), 0).confirm(1L, confirmDto(BigDecimal.ONE)));
        assertTrue(ex.getMessage().contains("回写失败"));
    }

    @Test
    @DisplayName("详情返回剩余可转固量")
    void selectDetailReturnsRemainQty()
    {
        AssetCapitalization pending = pendingPool(new BigDecimal("3"), new BigDecimal("2"));
        AssetCapitalizationVO vo = confirmService(pending, new ArrayList<>()).selectDetail(1L);

        assertEquals(1L, vo.getPool().getId().longValue());
        assertEquals(0, BigDecimal.ONE.compareTo(vo.getRemainQty()));
    }

    @Test
    @DisplayName("分页按公司/条件/验收日期闭区间过滤并倒序")
    void selectPageFiltersAndOrders()
    {
        AssetCapitalizationServiceImpl service = confirmService(pendingPool(new BigDecimal("3"), BigDecimal.ZERO),
                new ArrayList<>());
        AssetCapitalizationQuery query = new AssetCapitalizationQuery();
        query.setCapitalStatus("PENDING");
        query.setReceiptNo("GR-2026");
        query.setKeyword("CNC");
        Map<String, Object> params = new HashMap<>();
        params.put("beginTime", "2026-12-01");
        params.put("endTime", "2026-12-31");
        query.setParams(params);

        service.selectPage(new Page<>(1, 10), query);

        String sql = lastPageWrapper.getSqlSegment();
        assertTrue(sql != null && sql.contains("company_id"));
        assertTrue(sql.contains("capital_status"));
        assertTrue(sql.contains("receipt_no"));
        assertTrue(sql.contains("receipt_date"));
        assertTrue(sql.toUpperCase().contains("ORDER BY"));
        assertTrue(lastPageWrapper.getParamNameValuePairs().containsValue(LocalDate.of(2026, 12, 1)));
        assertTrue(lastPageWrapper.getParamNameValuePairs().containsValue(LocalDate.of(2026, 12, 31)));
    }

    private AssetCapitalization pendingPool(BigDecimal qualified, BigDecimal capitalized)
    {
        AssetCapitalization row = new AssetCapitalization();
        row.setId(1L);
        row.setCompanyId(1L);
        row.setCapitalizationNo("CAP-20261204-0001");
        row.setReceiptId(9L);
        row.setReceiptNo("GR-202612-0001");
        row.setReceiptItemId(7L);
        row.setPoId(5L);
        row.setPoNo("PO-202612-0001");
        row.setSupplierId(3L);
        row.setSupplierName("供应商A");
        row.setMaterialId(11L);
        row.setMaterialName("CNC 加工中心");
        row.setUnitName("台");
        row.setAssetCategory("EQUIPMENT");
        row.setQualifiedQty(qualified);
        row.setCapitalizedQty(capitalized);
        row.setUnitPrice(new BigDecimal("12000.0000"));
        row.setReceiptDate(LocalDate.of(2026, 12, 4));
        row.setCapitalStatus("PENDING");
        return row;
    }

    private AssetCapitalizationServiceImpl confirmService(AssetCapitalization row, List<AssetInfoSaveDTO> captured)
    {
        return confirmService(row, captured, 1);
    }

    private AssetCapitalizationServiceImpl confirmService(AssetCapitalization row, List<AssetInfoSaveDTO> captured,
            int updateResult)
    {
        AssetCapitalizationServiceImpl service = new AssetCapitalizationServiceImpl();
        AssetTestSupport.inject(service, AssetCapitalizationServiceImpl.class, "capitalizationMapper",
                AssetTestSupport.proxy(AssetCapitalizationMapper.class, (m, a) -> {
                    switch (m)
                    {
                        case "selectByIdForUpdate":
                            assertEquals(1L, ((Long) a[0]).longValue());
                            return row;
                        case "selectById":
                            return row;
                        case "selectPage":
                            lastPageWrapper = (LambdaQueryWrapper<AssetCapitalization>) a[1];
                            return a[0];
                        case "update":
                            // 回写必须是 update wrapper：SET 里必须有状态列，转固路径还必须有
                            // 累计量/末次资产/展示操作人，防止 impl 删掉 set 后只改内存镜像也能全绿
                            LambdaUpdateWrapper<AssetCapitalization> updateWrapper =
                                    (LambdaUpdateWrapper<AssetCapitalization>) a[1];
                            String sqlSet = updateWrapper.getSqlSet();
                            assertTrue(sqlSet != null && sqlSet.contains("capital_status"));
                            if (sqlSet.contains("discard_reason"))
                            {
                                assertTrue(sqlSet.contains("update_by_name"));
                            }
                            else
                            {
                                assertTrue(sqlSet.contains("capitalized_qty"));
                                assertTrue(sqlSet.contains("last_asset_id"));
                                assertTrue(sqlSet.contains("update_by_name"));
                            }
                            return updateResult;
                        default:
                            throw new UnsupportedOperationException(m);
                    }
                }));
        AssetTestSupport.inject(service, AssetCapitalizationServiceImpl.class, "assetInfoService",
                AssetTestSupport.proxy(IAssetInfoService.class, (m, a) -> {
                    captured.add((AssetInfoSaveDTO) a[0]);
                    return 500L + captured.size();
                }));
        return service;
    }

    private static AssetCapitalizationConfirmDTO confirmDto(BigDecimal qty)
    {
        AssetCapitalizationConfirmDTO dto = new AssetCapitalizationConfirmDTO();
        dto.setQty(qty);
        dto.setDeptId(21L);
        dto.setCustodianId(22L);
        dto.setSiteId(23L);
        dto.setEnableDate(LocalDate.of(2026, 12, 4));
        dto.setUsefulLifeMonths(60);
        dto.setResidualRate(new BigDecimal("5.00"));
        dto.setDepreciationMethod("STRAIGHT_LINE");
        dto.setWarrantyExpireDate(LocalDate.of(2028, 12, 4));
        return dto;
    }

    private static boolean verifiedDeleted;

    /** 分页查询捕获的 wrapper（selectPageFiltersAndOrders 断言用） */
    private LambdaQueryWrapper<AssetCapitalization> lastPageWrapper;

    /** 非空时 insert 抛 uk 冲突（模拟并发/取号异常），值即唯一键名 */
    private String insertConflictKey;

    /** existsCount：按 receiptItemId 返回已存在的池行数；capitalizedCount：按 receiptId 返回已转固行数 */
    private AssetCapitalizationServiceImpl service(Function<Long, Long> existsCount)
    {
        return service(existsCount, receiptId -> 0L);
    }

    private AssetCapitalizationServiceImpl service(Function<Long, Long> existsCount,
            Function<Long, Long> capitalizedCount)
    {
        verifiedDeleted = false;
        AssetCapitalizationServiceImpl service = new AssetCapitalizationServiceImpl();
        AssetTestSupport.inject(service, AssetCapitalizationServiceImpl.class, "capitalizationMapper",
                AssetTestSupport.proxy(AssetCapitalizationMapper.class, (m, a) -> {
                    switch (m)
                    {
                        case "selectCount":
                            // 幂等预检：必须按 company_id + receipt_item_id 过滤（实参 receiptItemId = 7）
                            LambdaQueryWrapper<AssetCapitalization> wrapper = (LambdaQueryWrapper<AssetCapitalization>) a[0];
                            String sql = wrapper.getSqlSegment();
                            assertTrue(sql != null && sql.contains("receipt_item_id"));
                            assertTrue(sql.contains("company_id"));
                            assertTrue(wrapper.getParamNameValuePairs().containsValue(7L));
                            return existsCount.apply(7L);
                        case "selectList":
                            // 作废守卫：必须按 company_id + receipt_id 加锁当前读（实参 receiptId = 9）
                            LambdaQueryWrapper<AssetCapitalization> guardWrapper =
                                    (LambdaQueryWrapper<AssetCapitalization>) a[0];
                            String guardSql = guardWrapper.getSqlSegment();
                            assertTrue(guardSql != null && guardSql.contains("receipt_id")
                                    && guardSql.contains("company_id"));
                            assertTrue(guardSql.contains("FOR UPDATE"));
                            assertTrue(guardWrapper.getParamNameValuePairs().containsValue(9L));
                            List<AssetCapitalization> guardRows = new ArrayList<>();
                            for (long i = capitalizedCount.apply(9L); i > 0; i--)
                            {
                                AssetCapitalization locked = new AssetCapitalization();
                                locked.setCapitalizedQty(BigDecimal.ONE);
                                guardRows.add(locked);
                            }
                            return guardRows;
                        case "insert":
                            if (insertConflictKey != null)
                            {
                                throw new DuplicateKeyException(
                                        "Duplicate entry for key 'asset_capitalization." + insertConflictKey + "'");
                            }
                            AssetCapitalization row = (AssetCapitalization) a[0];
                            row.setId(100L + pool.size());
                            pool.add(row);
                            return 1;
                        case "delete":
                            // 删除必须限定 company_id + receipt_id（实参 receiptId = 9），防止删错范围；
                            // 范围已由前置锁定读覆盖，不再重复 capitalized_qty 条件
                            LambdaQueryWrapper<AssetCapitalization> deleteWrapper =
                                    (LambdaQueryWrapper<AssetCapitalization>) a[0];
                            String deleteSql = deleteWrapper.getSqlSegment();
                            assertTrue(deleteSql != null && deleteSql.contains("receipt_id")
                                    && deleteSql.contains("company_id"));
                            assertTrue(deleteWrapper.getParamNameValuePairs().containsValue(9L));
                            verifiedDeleted = true;
                            return 1;
                        default:
                            throw new UnsupportedOperationException(m);
                    }
                }));
        AssetTestSupport.inject(service, AssetCapitalizationServiceImpl.class, "businessCodeService",
                AssetTestSupport.proxy(IBusinessCodeService.class, (m, a) -> "CAP-20261204-0001"));
        return service;
    }

    private static AssetCapitalizationSourceCommand command(BigDecimal qualifiedQty, BigDecimal unitPrice)
    {
        AssetCapitalizationSourceCommand command = new AssetCapitalizationSourceCommand();
        command.setReceiptId(9L);
        command.setReceiptNo("GR-202612-0001");
        command.setReceiptDate(LocalDate.of(2026, 12, 4));
        command.setSupplierId(3L);
        command.setSupplierName("供应商A");
        command.setPoId(5L);
        command.setPoNo("PO-202612-0001");
        AssetCapitalizationSourceCommand.Line line = new AssetCapitalizationSourceCommand.Line();
        line.setReceiptItemId(7L);
        line.setPoItemId(8L);
        line.setMaterialId(11L);
        line.setMaterialCode("M-001");
        line.setMaterialName("CNC 加工中心");
        line.setSpecModel("XK-850");
        line.setUnitName("台");
        line.setQualifiedQty(qualifiedQty);
        line.setUnitPrice(unitPrice);
        line.setAssetCategory("EQUIPMENT");
        command.setLines(List.of(line));
        return command;
    }
}
