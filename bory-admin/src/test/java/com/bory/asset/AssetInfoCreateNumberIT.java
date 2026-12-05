package com.bory.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.asset.domain.AssetEquipmentInfo;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.domain.dto.AssetInfoQuery;
import com.bory.asset.domain.dto.AssetInfoSaveDTO;
import com.bory.asset.mapper.AssetEquipmentInfoMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.service.IAssetInfoService;
import com.bory.common.exception.ServiceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * 资产建档发号端到端验证：insertAsset → BusinessNumberService(ASSET_INFO) → 分类-年月-流水。
 * <p>
 * 本类带 {@link Transactional}，测试结束整体回滚：不落资产主档、不回写流水、不写发号日志。
 * 手工运行：<pre>mvn test -pl bory-admin -Dtest=AssetInfoCreateNumberIT</pre>
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@SpringBootTest
@Transactional
class AssetInfoCreateNumberIT
{
    /** 国标细类 C01010301 工作台（末级、已配置 60 月 / 5% 默认折旧） */
    private static final Long CATEGORY_ID = 2128796513068146690L;

    @Autowired
    private IAssetInfoService assetInfoService;

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private AssetEquipmentInfoMapper equipmentMapper;

    @Test
    void insertAsset_shouldGenerateCodeByBusinessNumberEngine()
    {
        AssetInfoSaveDTO dto = new AssetInfoSaveDTO();
        dto.setAssetName("编号链路验证-临时");
        dto.setAssetCategory("GENERAL");
        dto.setCategoryId(CATEGORY_ID);
        dto.setAcquisitionType("DOMESTIC");
        dto.setOriginalValue(new BigDecimal("1000.00"));

        Long id = assetInfoService.insertAsset(dto);
        AssetInfo saved = assetInfoMapper.selectById(id);
        assertNotNull(saved, "资产主档应插入成功");
        assertTrue(saved.getAssetCode().matches("^C01010301-\\d{6}-\\d{3}$"),
                "资产编号应为 分类-年月-三位流水，实际 " + saved.getAssetCode());
        // 折旧参数由分类默认值带出（60 月 / 5%）
        assertTrue(saved.getUsefulLifeMonths() != null && saved.getUsefulLifeMonths() == 60,
                "应带出分类默认年限 60 月");
    }

    /**
     * 分类扩展不是必填：设备大类下用户未填任何扩展字段时，前端会带出空对象，
     * 后端应视为「未填写」跳过落库，不产生空扩展行（不是所有固定资产都是设备）。
     */
    @Test
    void insertAsset_withEmptyExtensionPayload_shouldSkipExtensionRow()
    {
        AssetInfoSaveDTO dto = new AssetInfoSaveDTO();
        dto.setAssetName("空扩展验证-临时");
        dto.setAssetCategory("EQUIPMENT");
        dto.setCategoryId(CATEGORY_ID);
        dto.setAcquisitionType("DOMESTIC");
        dto.setOriginalValue(new BigDecimal("2000.00"));
        dto.setEquipment(new AssetEquipmentInfo());

        Long id = assetInfoService.insertAsset(dto);
        assertEquals(0, equipmentMapper.selectCount(new LambdaQueryWrapper<AssetEquipmentInfo>()
                .eq(AssetEquipmentInfo::getAssetId, id)), "空扩展对象不应落库");
    }

    /** 取得方式建档必填：不传时应直接拒绝，不落库、不消耗发号流水 */
    @Test
    void insertAsset_withoutAcquisitionType_shouldBeRejected()
    {
        AssetInfoSaveDTO dto = new AssetInfoSaveDTO();
        dto.setAssetName("取得方式必填验证-临时");
        dto.setAssetCategory("GENERAL");
        dto.setCategoryId(CATEGORY_ID);
        dto.setOriginalValue(new BigDecimal("3000.00"));

        ServiceException ex = assertThrows(ServiceException.class, () -> assetInfoService.insertAsset(dto));
        assertTrue(ex.getMessage().contains("取得方式不能为空"), ex.getMessage());
    }

    /** 取得方式取值范围：白名单外的码值一律拒绝 */
    @Test
    void insertAsset_withIllegalAcquisitionType_shouldBeRejected()
    {
        AssetInfoSaveDTO dto = new AssetInfoSaveDTO();
        dto.setAssetName("取得方式非法验证-临时");
        dto.setAssetCategory("GENERAL");
        dto.setCategoryId(CATEGORY_ID);
        dto.setAcquisitionType("UNKNOWN");
        dto.setOriginalValue(new BigDecimal("4000.00"));

        ServiceException ex = assertThrows(ServiceException.class, () -> assetInfoService.insertAsset(dto));
        assertTrue(ex.getMessage().contains("取得方式不合法"), ex.getMessage());
    }

    /**
     * 折旧到期派生字段：列表按「折旧开始日期 + 使用寿命」派生到期日与是否到期。
     * 覆盖已到期、未到期、缺折旧开始日期三种场景（缺参数时由前端显示「-」）。
     */
    @Test
    void selectAssetPage_shouldDeriveDepreciationExpiry()
    {
        String prefix = "到期派生验证-临时";
        LocalDate today = LocalDate.now();
        Long expiredId = insertForExpiryCheck(prefix + "-已到期", today.minusYears(2), 12);
        Long activeId = insertForExpiryCheck(prefix + "-未到期", today, 60);
        Long blankId = insertForExpiryCheck(prefix + "-缺日期", null, 60);

        AssetInfoQuery query = new AssetInfoQuery();
        query.setKeyword(prefix);
        IPage<AssetInfo> page = assetInfoService.selectAssetPage(new Page<>(1, 10), query);
        List<AssetInfo> records = page.getRecords();
        Map<Long, AssetInfo> byId = records.stream()
                .collect(Collectors.toMap(AssetInfo::getId, Function.identity()));

        AssetInfo expired = byId.get(expiredId);
        assertNotNull(expired, "已到期资产应出现在列表中");
        assertEquals(today.minusYears(2).plusMonths(12), expired.getDepreciationExpireDate(), "到期日应为开始日期加使用寿命");
        assertEquals(Boolean.TRUE, expired.getDepreciationExpired(), "超过使用年限应标记已到期");

        AssetInfo active = byId.get(activeId);
        assertNotNull(active, "未到期资产应出现在列表中");
        assertEquals(today.plusMonths(60), active.getDepreciationExpireDate());
        assertEquals(Boolean.FALSE, active.getDepreciationExpired(), "未超过使用年限应标记未到期");

        AssetInfo blank = byId.get(blankId);
        assertNotNull(blank, "缺折旧开始日期的资产应出现在列表中");
        assertNull(blank.getDepreciationExpireDate(), "缺折旧开始日期时到期日应为空");
        assertNull(blank.getDepreciationExpired(), "缺折旧开始日期时是否到期应为空");
    }

    /** 插入一条指定折旧开始日期与使用寿命的临时资产；无开始日期时用 NEXT_MONTH 避免 MANUAL 校验 */
    private Long insertForExpiryCheck(String name, LocalDate startDate, Integer months)
    {
        AssetInfoSaveDTO dto = new AssetInfoSaveDTO();
        dto.setAssetName(name);
        dto.setAssetCategory("GENERAL");
        dto.setCategoryId(CATEGORY_ID);
        dto.setAcquisitionType("DOMESTIC");
        dto.setOriginalValue(new BigDecimal("500.00"));
        if (startDate == null)
        {
            dto.setDepreciationStartRule("NEXT_MONTH");
        }
        dto.setDepreciationStartDate(startDate);
        dto.setUsefulLifeMonths(months);
        return assetInfoService.insertAsset(dto);
    }
}
