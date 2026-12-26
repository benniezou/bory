package com.bory.eam.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Collection;

import com.bory.eam.listener.AssetScrapEquipmentListener;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.fms.asset.event.AssetChangeEvent;
import com.bory.eam.equipment.domain.EamEquipment;
import com.bory.eam.equipment.mapper.EamEquipmentMapper;

/**
 * {@link AssetScrapEquipmentListener} 的联动断言。
 * <p>
 * 断言的是"改写语句的形状"而非行数：谓词少了 {@code equipment_status <> 'SCRAPPED'} 就不幂等，
 * 少了 {@code asset_id =} 会全表刷状态，少了 version 递增会绕过乐观锁。
 * 列名断言用 md_equipment 的词表，实体改回旧表时会红。
 * </p>
 *
 * @author bory
 */
@ExtendWith(MockitoExtension.class)
class AssetScrapEquipmentListenerTest
{
    @Mock
    private EamEquipmentMapper equipmentMapper;

    @InjectMocks
    private AssetScrapEquipmentListener listener;

    /** 单测里没有 Mapper 扫描，LambdaUpdateWrapper 解析列名需要预先注册 TableInfo */
    @BeforeAll
    static void initTableInfo()
    {
        if (TableInfoHelper.getTableInfo(EamEquipment.class) == null)
        {
            MybatisConfiguration configuration = new MybatisConfiguration();
            MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
            assistant.setCurrentNamespace(EamEquipmentMapper.class.getName());
            TableInfoHelper.initTableInfo(assistant, EamEquipment.class);
        }
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<EamEquipment> captureScrapUpdate()
    {
        ArgumentCaptor<Wrapper<EamEquipment>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(equipmentMapper).update(isNull(), captor.capture());
        return (LambdaUpdateWrapper<EamEquipment>) captor.getValue();
    }

    /** 落点必须在身份主表上：改回 eam_equipment 会让联动写进已停写的旧表，界面读不到 */
    @Test
    void equipmentTableIsIdentityMaster()
    {
        assertEquals("md_equipment",
                TableInfoHelper.getTableInfo(EamEquipment.class).getTableName());
    }

    @Test
    void scrapEventRewritesLinkedEquipmentWithGuardedSparseUpdate()
    {
        when(equipmentMapper.update(isNull(), any())).thenReturn(1);

        listener.onAssetChanged(new AssetChangeEvent(1001L, AssetChangeEvent.TYPE_SCRAP));

        LambdaUpdateWrapper<EamEquipment> wrapper = captureScrapUpdate();
        String where = wrapper.getTargetSql();
        String set = wrapper.getSqlSet();
        Collection<Object> params = wrapper.getParamNameValuePairs().values();

        assertTrue(where.contains("asset_id = "), "缺少资产定位条件会全表刷状态: " + where);
        assertTrue(where.contains("equipment_status <> "), "缺少状态谓词则重复投递不幂等: " + where);
        assertTrue(set.contains("equipment_status=") || set.contains("equipment_status ="), "未写设备状态: " + set);
        assertTrue(set.contains("update_by_name="), "未写更新人姓名快照: " + set);
        assertTrue(set.contains("version = version + 1"), "未递增乐观锁版本: " + set);
        assertTrue(params.contains(1001L), "参数里没有事件携带的 assetId: " + params);
        assertTrue(params.contains("SCRAPPED"), "参数里没有 SCRAPPED: " + params);
        assertFalse(set.contains("is_deleted"), "不应由联动改动逻辑删除列: " + set);
    }

    @Test
    void changeTypeWithoutScrapSemanticsLeavesEquipmentUntouched()
    {
        listener.onAssetChanged(new AssetChangeEvent(1001L, "TRANSFER"));
        listener.onAssetChanged(new AssetChangeEvent(1001L, "CUSTODIAN"));

        verifyNoInteractions(equipmentMapper);
    }

    @Test
    void blankEventIsIgnored()
    {
        listener.onAssetChanged(null);
        listener.onAssetChanged(new AssetChangeEvent(null, AssetChangeEvent.TYPE_SCRAP));

        verifyNoInteractions(equipmentMapper);
    }
}
