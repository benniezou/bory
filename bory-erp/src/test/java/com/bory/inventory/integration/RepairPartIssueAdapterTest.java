package com.bory.inventory.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import com.bory.eam.domain.dto.RepairPartIssueCommand;
import com.bory.eam.domain.vo.RepairPartIssueDraftView;
import com.bory.inventory.domain.InventoryIssue;
import com.bory.inventory.domain.InventoryIssueItem;
import com.bory.inventory.service.IInventoryIssueService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link RepairPartIssueAdapter} 的映射断言。
 * <p>
 * 端口把资产侧的备件领料参数改写为库存出库单，风险在逐字段映射被漏；
 * 断言头/行每个字段一一落到出库单，漏一个字段即红。
 * </p>
 *
 * @author bory
 */
@ExtendWith(MockitoExtension.class)
class RepairPartIssueAdapterTest
{
    @Mock
    private IInventoryIssueService inventoryIssueService;

    @InjectMocks
    private RepairPartIssueAdapter adapter;

    @Test
    void selectDraft_mapsHeaderFields()
    {
        InventoryIssue draft = new InventoryIssue();
        draft.setId(900L);
        draft.setIssueNo("CK202612110001");
        draft.setWarehouseSiteId(12L);
        when(inventoryIssueService.selectDraftBySourceDoc("REPAIR_PART", "ASSET_REPAIR", 7L)).thenReturn(draft);

        RepairPartIssueDraftView view = adapter.selectDraft("REPAIR_PART", "ASSET_REPAIR", 7L);

        assertEquals(900L, view.getId());
        assertEquals("CK202612110001", view.getIssueNo());
        assertEquals(12L, view.getWarehouseSiteId());
    }

    @Test
    void selectDraft_absent_returnsNull()
    {
        when(inventoryIssueService.selectDraftBySourceDoc("REPAIR_PART", "ASSET_REPAIR", 8L)).thenReturn(null);

        assertNull(adapter.selectDraft("REPAIR_PART", "ASSET_REPAIR", 8L));
    }

    @Test
    void createIssue_mapsHeaderAndItems()
    {
        RepairPartIssueCommand command = new RepairPartIssueCommand();
        command.setIssueType("REPAIR_PART");
        command.setSourceDocType("ASSET_REPAIR");
        command.setSourceDocId(7L);
        command.setSourceDocNo("WX202612110001");
        command.setWarehouseSiteId(12L);
        command.setHandlerName("张三");
        command.setReceivingDept("设备部");
        command.setItems(List.of(item(501L, 3001L, "LOT-A", 21L, 22L)));
        when(inventoryIssueService.createIssue(any(InventoryIssue.class), eq("op"))).thenReturn(88L);

        Long issueId = adapter.createIssue(command, "op");

        assertEquals(88L, issueId);
        ArgumentCaptor<InventoryIssue> captor = ArgumentCaptor.forClass(InventoryIssue.class);
        verify(inventoryIssueService).createIssue(captor.capture(), eq("op"));
        InventoryIssue issued = captor.getValue();
        assertEquals("REPAIR_PART", issued.getIssueType());
        assertEquals("ASSET_REPAIR", issued.getSourceDocType());
        assertEquals(7L, issued.getSourceDocId());
        assertEquals("WX202612110001", issued.getSourceDocNo());
        assertEquals(12L, issued.getWarehouseSiteId());
        assertEquals("张三", issued.getHandlerName());
        assertEquals("设备部", issued.getReceivingDept());
        assertEquals(1, issued.getItems().size());
        InventoryIssueItem line = issued.getItems().get(0);
        assertEquals(501L, line.getSourceLineId());
        assertEquals(3001L, line.getMaterialId());
        assertEquals(0, new BigDecimal("2.5000").compareTo(line.getIssueQty()));
        assertEquals("LOT-A", line.getLotNo());
        assertEquals(21L, line.getZoneSiteId());
        assertEquals(22L, line.getLocationSiteId());
    }

    @Test
    void appendItems_mapsItemsAndDelegates()
    {
        adapter.appendItems(900L, List.of(item(502L, 3002L, null, 23L, 24L)), "op");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<InventoryIssueItem>> captor = ArgumentCaptor.forClass(List.class);
        verify(inventoryIssueService).appendIssueItems(eq(900L), captor.capture(), eq("op"));
        assertEquals(1, captor.getValue().size());
        InventoryIssueItem line = captor.getValue().get(0);
        assertEquals(502L, line.getSourceLineId());
        assertEquals(3002L, line.getMaterialId());
        assertNull(line.getLotNo());
        assertEquals(23L, line.getZoneSiteId());
        assertEquals(24L, line.getLocationSiteId());
    }

    @Test
    void createIssue_withoutItems_passesEmptyList()
    {
        RepairPartIssueCommand command = new RepairPartIssueCommand();
        when(inventoryIssueService.createIssue(any(InventoryIssue.class), eq("op"))).thenReturn(89L);

        adapter.createIssue(command, "op");

        ArgumentCaptor<InventoryIssue> captor = ArgumentCaptor.forClass(InventoryIssue.class);
        verify(inventoryIssueService).createIssue(captor.capture(), eq("op"));
        assertEquals(0, captor.getValue().getItems().size());
    }

    private static RepairPartIssueCommand.Item item(Long sourceLineId, Long materialId, String lotNo,
            Long zoneSiteId, Long locationSiteId)
    {
        RepairPartIssueCommand.Item item = new RepairPartIssueCommand.Item();
        item.setSourceLineId(sourceLineId);
        item.setMaterialId(materialId);
        item.setIssueQty(new BigDecimal("2.5"));
        item.setLotNo(lotNo);
        item.setZoneSiteId(zoneSiteId);
        item.setLocationSiteId(locationSiteId);
        return item;
    }
}
