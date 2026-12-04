package com.bory.outsource.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.OsMoldTransfer;
import com.bory.outsource.domain.OsOrderMold;
import com.bory.outsource.domain.dto.OsMoldTransferDTO;
import com.bory.outsource.mapper.OsMoldTransferMapper;
import com.bory.outsource.mapper.OsOrderMoldMapper;
import com.bory.outsource.service.impl.OutsourceMoldServiceImpl;
import com.bory.outsource.support.OutsourceTestSupport;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 模具流转单测：借出/归还状态机、模次快照、未归还流水守卫与分页过滤。
 *
 * @author bory
 * @date 2026-12-02
 */
class OutsourceMoldServiceImplTest
{
    private final Map<Long, OsOrderMold> molds = new LinkedHashMap<>();

    private final List<OsMoldTransfer> transfers = new ArrayList<>();

    private final List<OsMoldTransfer> inserted = new ArrayList<>();

    private final Map<Long, OsOrderMold> moldUpdates = new LinkedHashMap<>();

    private final AtomicLong ids = new AtomicLong(5000);

    private final AtomicLong codeSeq = new AtomicLong();

    private Object pageWrapper;

    private OutsourceMoldServiceImpl service;

    @BeforeEach
    void setUp() throws Exception
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                OsMoldTransfer.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                OsOrderMold.class);

        service = new OutsourceMoldServiceImpl();
        OutsourceTestSupport.inject(service, "moldTransferMapper", moldTransferMapper());
        OutsourceTestSupport.inject(service, "orderMoldMapper", orderMoldMapper());
        OutsourceTestSupport.inject(service, "businessCodeService", businessCodeService());
    }

    private OsOrderMold mold(Long id, String owner, String status, int accumulated)
    {
        OsOrderMold mold = new OsOrderMold();
        mold.setId(id);
        mold.setOrderId(101L);
        mold.setOrderDetailId(201L);
        mold.setAssetId(301L);
        mold.setAssetCode("MOLD-A");
        mold.setAssetName("一号模具");
        mold.setMoldOwner(owner);
        mold.setCavityCount(2);
        mold.setLifeShots(10000);
        mold.setAccumulatedShots(accumulated);
        mold.setMoldStatus(status);
        molds.put(id, mold);
        return mold;
    }

    private OsMoldTransfer transfer(Long id, Long moldId, String type, int shotsBefore)
    {
        OsMoldTransfer transfer = new OsMoldTransfer();
        transfer.setId(id);
        transfer.setTransferNo("OMT-" + id);
        transfer.setOrderId(101L);
        transfer.setOrderMoldId(moldId);
        transfer.setAssetId(301L);
        transfer.setTransferType(type);
        transfer.setTransferDate(LocalDate.of(2026, 11, 1));
        transfer.setShotsBefore(shotsBefore);
        transfers.add(transfer);
        return transfer;
    }

    @Test
    @DisplayName("借出：企业模具 AT_COMPANY 生成 OUT，shotsBefore 取累计模次并置 AT_SUPPLIER")
    void transferOutInsertsOutAndMarksAtSupplier()
    {
        mold(11L, "COMPANY", "AT_COMPANY", 120);
        OsMoldTransferDTO dto = new OsMoldTransferDTO();
        dto.setOrderMoldId(11L);
        dto.setTransferDate(LocalDate.of(2026, 12, 5));
        dto.setReceiver("王五");

        service.transferOut(dto, "alice");

        assertEquals(1, inserted.size());
        OsMoldTransfer saved = inserted.get(0);
        assertNotNull(saved.getId());
        assertEquals("OMT-1", saved.getTransferNo());
        assertEquals(101L, saved.getOrderId());
        assertEquals(11L, saved.getOrderMoldId());
        assertEquals(301L, saved.getAssetId());
        assertEquals("OUT", saved.getTransferType());
        assertEquals(LocalDate.of(2026, 12, 5), saved.getTransferDate());
        assertEquals(120, saved.getShotsBefore());
        assertNull(saved.getShotsAfter());
        assertEquals("王五", saved.getReceiver());
        assertEquals("alice", saved.getHandleBy());
        assertEquals("AT_SUPPLIER", moldUpdates.get(11L).getMoldStatus());
    }

    @Test
    @DisplayName("借出：已归还 RETURNED 的模具允许再次借出，日期缺省取当天")
    void transferOutAcceptsReturnedMold()
    {
        mold(11L, "COMPANY", "RETURNED", 150);
        OsMoldTransferDTO dto = new OsMoldTransferDTO();
        dto.setOrderMoldId(11L);

        service.transferOut(dto, "alice");

        assertEquals(LocalDate.now(), inserted.get(0).getTransferDate());
        assertEquals("AT_SUPPLIER", moldUpdates.get(11L).getMoldStatus());
    }

    @Test
    @DisplayName("借出：供应商所有模具拒绝")
    void transferOutRejectsSupplierOwnedMold()
    {
        mold(11L, "SUPPLIER", "AT_COMPANY", 0);
        OsMoldTransferDTO dto = new OsMoldTransferDTO();
        dto.setOrderMoldId(11L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.transferOut(dto, "alice"));

        assertTrue(ex.getMessage().contains("OS_MOLD_TRANSFER_OWNER_INVALID"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("借出：模具已在供应商处拒绝")
    void transferOutRejectsMoldNotAtCompany()
    {
        mold(11L, "COMPANY", "AT_SUPPLIER", 0);
        OsMoldTransferDTO dto = new OsMoldTransferDTO();
        dto.setOrderMoldId(11L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.transferOut(dto, "alice"));

        assertTrue(ex.getMessage().contains("OS_MOLD_TRANSFER_STATUS_INVALID"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("借出：状态回退但存在未归还 OUT 时拒绝")
    void transferOutRejectsOpenOutTransfer()
    {
        mold(11L, "COMPANY", "AT_COMPANY", 0);
        transfer(801L, 11L, "OUT", 0);
        OsMoldTransferDTO dto = new OsMoldTransferDTO();
        dto.setOrderMoldId(11L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.transferOut(dto, "alice"));

        assertTrue(ex.getMessage().contains("OS_MOLD_TRANSFER_ALREADY_OUT"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("借出：模具不存在拒绝")
    void transferOutRejectsMissingMold()
    {
        OsMoldTransferDTO dto = new OsMoldTransferDTO();
        dto.setOrderMoldId(999L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.transferOut(dto, "alice"));

        assertTrue(ex.getMessage().contains("OS_MOLD_TRANSFER_MOLD_NOT_FOUND"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("归还：最新 OUT 生成 RETURN，shotsAfter 取当前累计并置 RETURNED")
    void returnBackInsertsReturnAndMarksReturned()
    {
        mold(11L, "COMPANY", "AT_SUPPLIER", 150);
        OsMoldTransfer out = transfer(801L, 11L, "OUT", 120);

        service.returnBack(out.getId(), "bob");

        assertEquals(1, inserted.size());
        OsMoldTransfer saved = inserted.get(0);
        assertEquals("RETURN", saved.getTransferType());
        assertEquals("OMT-1", saved.getTransferNo());
        assertEquals(101L, saved.getOrderId());
        assertEquals(11L, saved.getOrderMoldId());
        assertEquals(301L, saved.getAssetId());
        assertEquals(120, saved.getShotsBefore());
        assertEquals(150, saved.getShotsAfter());
        assertEquals(LocalDate.now(), saved.getTransferDate());
        assertEquals("bob", saved.getHandleBy());
        assertEquals("RETURNED", moldUpdates.get(11L).getMoldStatus());
    }

    @Test
    @DisplayName("归还：当前累计小于借出前模次时 shotsAfter 取 before 兜底")
    void returnBackUsesShotsBeforeWhenAccumulatedRegressed()
    {
        mold(11L, "COMPANY", "AT_SUPPLIER", 100);
        OsMoldTransfer out = transfer(801L, 11L, "OUT", 120);

        service.returnBack(out.getId(), "bob");

        assertEquals(120, inserted.get(0).getShotsAfter());
    }

    @Test
    @DisplayName("归还：非 OUT 流水拒绝")
    void returnBackRejectsNonOutTransfer()
    {
        mold(11L, "COMPANY", "AT_SUPPLIER", 150);
        OsMoldTransfer back = transfer(802L, 11L, "RETURN", 120);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.returnBack(back.getId(), "bob"));

        assertTrue(ex.getMessage().contains("OS_MOLD_TRANSFER_OUT_NOT_FOUND"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("归还：模具不在供应商处拒绝")
    void returnBackRejectsMoldNotAtSupplier()
    {
        mold(11L, "COMPANY", "AT_COMPANY", 150);
        OsMoldTransfer out = transfer(801L, 11L, "OUT", 120);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.returnBack(out.getId(), "bob"));

        assertTrue(ex.getMessage().contains("OS_MOLD_TRANSFER_STATUS_INVALID"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("归还：存在更新的借出流水时拒绝旧单归还")
    void returnBackRejectsStaleOut()
    {
        mold(11L, "COMPANY", "AT_SUPPLIER", 150);
        OsMoldTransfer old = transfer(801L, 11L, "OUT", 120);
        transfer(900L, 11L, "OUT", 150);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.returnBack(old.getId(), "bob"));

        assertTrue(ex.getMessage().contains("OS_MOLD_TRANSFER_NOT_LATEST"), ex.getMessage());
        assertEquals(0, inserted.size());
    }

    @Test
    @DisplayName("分页：按订单/类型/日期范围过滤并排序")
    void selectTransferPageFiltersAndPaging()
    {
        transfer(801L, 11L, "OUT", 120);
        Page<OsMoldTransfer> page = new Page<>(1, 10);
        OsMoldTransfer query = new OsMoldTransfer();
        query.setOrderId(101L);
        query.setTransferType("OUT");
        query.getParams().put("beginTime", "2026-11-01");
        query.getParams().put("endTime", "2026-11-30");

        service.selectTransferPage(page, query);

        assertEquals(1, page.getRecords().size());
        assertEquals(801L, page.getRecords().get(0).getId());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) pageWrapper;
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("order_id"), sql);
        assertTrue(sql.contains("transfer_type"), sql);
        assertTrue(sql.contains("transfer_date"), sql);
        assertTrue(sql.contains("ORDER BY"), sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue(LocalDate.of(2026, 11, 1)), sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue(LocalDate.of(2026, 12, 1)), sql);
    }

    private OsMoldTransferMapper moldTransferMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("insert".equals(method.getName()))
            {
                OsMoldTransfer insert = (OsMoldTransfer) args[0];
                if (insert.getId() == null)
                {
                    insert.setId(ids.incrementAndGet());
                }
                transferred(insert);
                inserted.add(insert);
                return 1;
            }
            if ("selectOne".equals(method.getName()))
            {
                AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) args[0];
                assertTrue(wrapper.getSqlSegment().contains("order_mold_id"), wrapper.getSqlSegment());
                Long moldId = (Long) wrapper.getParamNameValuePairs().values().iterator().next();
                return transfers.stream()
                        .filter(t -> moldId.equals(t.getOrderMoldId()))
                        .max(Comparator.comparing(OsMoldTransfer::getId))
                        .orElse(null);
            }
            if ("selectById".equals(method.getName()))
            {
                Long id = (Long) args[0];
                return transfers.stream().filter(t -> id.equals(t.getId())).findFirst().orElse(null);
            }
            if ("selectPage".equals(method.getName()))
            {
                pageWrapper = args[1];
                Page<OsMoldTransfer> page = (Page<OsMoldTransfer>) args[0];
                page.setRecords(new ArrayList<>(transfers));
                return page;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsMoldTransferMapper.class, handler);
    }

    private void transferred(OsMoldTransfer insert)
    {
        transfers.add(insert);
    }

    private OsOrderMoldMapper orderMoldMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectByIdForUpdate".equals(method.getName()))
            {
                return molds.get((Long) args[0]);
            }
            if ("updateById".equals(method.getName()))
            {
                OsOrderMold update = (OsOrderMold) args[0];
                moldUpdates.put(update.getId(), update);
                OsOrderMold stored = molds.get(update.getId());
                if (stored != null && update.getMoldStatus() != null)
                {
                    stored.setMoldStatus(update.getMoldStatus());
                }
                return 1;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsOrderMoldMapper.class, handler);
    }

    private IBusinessCodeService businessCodeService()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("generate".equals(method.getName()))
            {
                return "OMT-" + codeSeq.incrementAndGet();
            }
            return null;
        };
        return OutsourceTestSupport.proxy(IBusinessCodeService.class, handler);
    }
}
