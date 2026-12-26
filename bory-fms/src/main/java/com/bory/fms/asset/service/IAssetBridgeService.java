package com.bory.fms.asset.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.asset.domain.AssetInfo;
import com.bory.fms.asset.domain.vo.AssetControlCardVO;

/**
 * 资产域对设备管理模块暴露的桥接服务。
 * <p>
 * 设备模块不得直接读写 asset_info：引入候选、引入状态回写、管制卡聚合一律经此接口，
 * 保证资产表始终是唯一财务事实源。
 * </p>
 *
 * @author bory
 */
public interface IAssetBridgeService
{
    /**
     * 查询指定分类范围内、尚未被设备引入的在用资产。
     *
     * @param page          分页参数
     * @param categoryCodes 分类编码规则：前缀匹配；以 {@code !} 开头表示排除前缀（如 B,!B0101）
     * @param keyword       财产编号/设备名称/制造厂商/保管单位关键字，可空
     */
    IPage<AssetInfo> pageUnintroducedAssets(Page<AssetInfo> page, List<String> categoryCodes, String keyword);

    /**
     * 引入前锁资产行（SELECT ... FOR UPDATE），并校验未删除。
     */
    AssetInfo lockAsset(Long assetId);

    /**
     * 回写设备引入状态：仅当当前为未引入时更新成功，用于并发幂等。
     *
     * @return true-本次抢占成功；false-已被其它请求引入
     */
    boolean markIntroduced(Long assetId);

    /**
     * 回退设备引入状态（解绑/删除设备档案时调用）。
     */
    void resetIntroduced(Long assetId);

    /**
     * 管制卡聚合：资产主档 + 折旧明细 + 移动履历 + 折旧汇总。
     */
    AssetControlCardVO getAssetCardDetail(Long assetId);
}
