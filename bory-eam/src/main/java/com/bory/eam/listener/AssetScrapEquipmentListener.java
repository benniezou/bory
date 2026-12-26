package com.bory.eam.listener;

import java.util.Date;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.bory.fms.asset.event.AssetChangeEvent;
import com.bory.fms.asset.service.impl.AssetAuditSupport;
import com.bory.eam.equipment.domain.EamEquipment;
import com.bory.eam.equipment.mapper.EamEquipmentMapper;

/**
 * 资产报废 → 设备档案联动监听器。
 *
 * <p>资产域在报废确认时发布 {@link AssetChangeEvent}，这里同事务把关联设备置为
 * {@code SCRAPPED}。此前该事件没有任何消费者，设备只能由运营在设备档案里手工置报废
 * （{@code EamEquipmentServiceImpl.updateEamEquipment} 还校验"资产未报废不能置报废"），
 * 于是出现"资产已报废、设备仍运行中"的长期不一致。</p>
 *
 * <p>与 {@code com.bory.quartz.listener.DispatchScheduleListener} 不同，这里<b>不吞异常</b>：
 * 联动失败必须让报废一起回滚，否则只是把不一致留到库里。</p>
 *
 * <p>变更单类型（调拨/领用/退库/保管人变更）当前<b>没有</b>联动实现：设备侧的
 * {@code workshop / line_name / responsible_person} 是运营可编辑字段，用资产快照覆盖会
 * 冲掉人工维护的车间与责任人，需要先定优先级再实现。</p>
 *
 * @author bory
 */
@Component
public class AssetScrapEquipmentListener
{
    /** 设备终态：与 EamEquipmentServiceImpl / EamMaintenanceTaskServiceImpl 的 "SCRAPPED" 同值 */
    private static final String EQUIP_SCRAPPED = "SCRAPPED";

    @Autowired
    private EamEquipmentMapper equipmentMapper;

    @EventListener
    public void onAssetChanged(AssetChangeEvent event)
    {
        if (event == null || event.getAssetId() == null
                || !AssetChangeEvent.TYPE_SCRAP.equals(event.getChangeType()))
        {
            return;
        }
        // 稀疏更新 + 状态谓词：uk_equipment_asset_active 保证至多一行，重复投递不会二次改写。
        // 返回值不校验：rows==0 表示该资产没有设备档案、或设备已是 SCRAPPED，都不该让报废失败。
        equipmentMapper.update(null, new LambdaUpdateWrapper<EamEquipment>()
                .eq(EamEquipment::getAssetId, event.getAssetId())
                .ne(EamEquipment::getStatus, EQUIP_SCRAPPED)
                .set(EamEquipment::getStatus, EQUIP_SCRAPPED)
                .set(EamEquipment::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(EamEquipment::getUpdateByName, AssetAuditSupport.currentOperatorName())
                .set(EamEquipment::getGmtModified, new Date())
                // wrapper 更新不走 @Version 拦截器，手工递增，避免在制品表单带着旧版本号回来覆盖
                .setSql("version = version + 1"));
    }
}
