package com.bory.fms.asset.gateway;

import com.bory.common.port.AssetRefQueryPort;
import com.bory.fms.asset.domain.AssetInfo;
import com.bory.fms.asset.mapper.AssetInfoMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * {@link AssetRefQueryPort} 的 FMS 侧适配（EAM-07 U13：PMC 委外模具行资产快照只读入口）。
 * 沿用 AssetInfoMapper#selectById 的逻辑删除过滤语义，只读不回写。
 *
 * @author bory
 * @date 2026-12-26
 */
@Component
public class AssetRefQueryPortImpl implements AssetRefQueryPort
{
    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Override
    public AssetRef findById(Long assetId)
    {
        if (assetId == null)
        {
            return null;
        }
        return toRef(assetInfoMapper.selectById(assetId));
    }

    private static AssetRef toRef(AssetInfo asset)
    {
        if (asset == null)
        {
            return null;
        }
        return new AssetRef(asset.getId(), asset.getAssetCode(), asset.getAssetName());
    }
}
