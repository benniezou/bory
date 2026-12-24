package com.bory.gad.asset.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.asset.domain.AssetInfo;
import com.bory.gad.asset.domain.dto.AssetInfoQuery;
import com.bory.gad.asset.domain.dto.AssetInfoSaveDTO;
import com.bory.gad.asset.domain.vo.AssetInfoDetailVO;
import com.bory.gad.asset.domain.vo.AssetInfoExcelVO;
import com.bory.gad.asset.domain.vo.AssetInfoStatsVO;
import com.bory.gad.asset.domain.vo.AssetTimelineVO;

/**
 * 资产主档服务：建档、编辑、删除守卫、查询与时间线
 * <p>
 * 建档（design §4.1）：编号为空走编码中心 ASSET_INFO 发号；净残值=原值×残值率/100（2 位 HALF_UP）；
 * 无保管人为 IDLE、有保管人为 IN_USE；部门/保管人/区域快照服务端回填，扩展按大类匹配，
 * 可生产产品由服务端回填物料快照；主档/扩展/产品/采购关联同一事务落库。
 * 编辑（design §4.2）：编号与大类不可变；已计提折旧锁财务字段；归属/位置改走变更单；SCRAPPED 仅允许改备注。
 * 删除（design §4.9）：仅 IDLE、累计折旧为 0、无变更/点检/维修/折旧/报废记录时允许，
 * 同事务清理扩展与关联。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IAssetInfoService
{
    /**
     * 资产建档（主档 + 扩展 + 可生产产品 + 采购关联，同一事务）
     *
     * @return 资产ID
     */
    Long insertAsset(AssetInfoSaveDTO dto);

    /**
     * 资产编辑：编号/大类不可变、财务锁、归属锁、SCRAPPED 仅改备注
     */
    void updateAsset(AssetInfoSaveDTO dto);

    /**
     * 资产逻辑删除：仅闲置、无折旧、无业务台账记录时允许
     */
    void deleteAsset(Long id);

    /**
     * 资产台账 Excel 导入：按资产编号匹配，留空自动发号。
     * <p>
     * 逐行独立事务，失败行不阻塞其它行；分类编码/部门名称/保管人/地点编码
     * 在导入时解析为内部 ID，复用建档与编辑的全部业务校验。
     * </p>
     *
     * @param list          Excel 行数据
     * @param updateSupport 已存在编号是否覆盖更新
     * @return 导入结果汇总（成功/失败明细）
     */
    String importAsset(List<AssetInfoExcelVO> list, boolean updateSupport);

    /**
     * 资产分页查询
     *
     * @param page  分页参数（由 Controller startPage 构造）
     * @param query 查询条件
     * @return 分页结果
     */
    IPage<AssetInfo> selectAssetPage(Page<AssetInfo> page, AssetInfoQuery query);

    /**
     * 资产详情：主档 + 命中的分类扩展 + 采购关联 + 可生产产品
     */
    AssetInfoDetailVO selectAssetDetail(Long id);

    /**
     * 资产时间线：变更/点检/维修/折旧/报废，按发生时间倒序
     */
    List<AssetTimelineVO> selectTimeline(Long id);

    /**
     * 资产统计：总数/在用/维修中/净值合计
     */
    AssetInfoStatsVO selectStats();

    /**
     * 资产下拉选项（排除 SCRAPPED）
     *
     * @param keyword 编号或名称关键字，可空
     */
    List<AssetInfo> selectOptions(String keyword);
}
