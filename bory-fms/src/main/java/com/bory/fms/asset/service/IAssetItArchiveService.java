package com.bory.fms.asset.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.asset.domain.vo.ItArchiveComputerVO;
import com.bory.fms.asset.domain.vo.ItArchiveImportResultVO;
import com.bory.fms.asset.domain.vo.ItArchivePortableVO;
import com.bory.fms.asset.domain.vo.ItArchiveServerVO;
import com.bory.fms.asset.domain.vo.ItImportCandidateVO;

/**
 * IT 档案（电脑/服务器/便携设备）引入式维护服务。
 * <p>
 * 与 EAM 设备档案引入模式对齐：独立档案列表 + 按资产分类引入（候选口径：
 * 对应分类、未报废、尚未引入），引入即创建草稿行（电脑/服务器以 hostname 占位，
 * 便携设备取 DDL 默认值），由列表行「编辑档案」进入面板补全。
 * </p>
 *
 * @author bory
 * @date 2026-12-07
 */
public interface IAssetItArchiveService
{
    /**
     * 可引入候选资产。
     *
     * @param itType 档案类型（COMPUTER/SERVER/PORTABLE）
     * @param keyword 资产编号/名称关键字
     * @return 候选列表
     */
    List<ItImportCandidateVO> listImportCandidates(String itType, String keyword);

    /**
     * 批量引入（部分成功语义：重复/报废/分类不符逐条跳过）。
     *
     * @param itType 档案类型（COMPUTER/SERVER/PORTABLE）
     * @param assetIds 资产ID集合
     * @return 引入结果
     */
    ItArchiveImportResultVO importAssets(String itType, List<Long> assetIds);

    /**
     * 电脑档案分页。
     *
     * @param page 分页参数
     * @param keyword 资产编号/名称/主机名/IP 关键字
     * @return 分页结果
     */
    IPage<ItArchiveComputerVO> pageComputers(Page<ItArchiveComputerVO> page, String keyword);

    /**
     * 服务器档案分页。
     *
     * @param page 分页参数
     * @param keyword 资产编号/名称/主机名/业务IP/机柜号关键字
     * @return 分页结果
     */
    IPage<ItArchiveServerVO> pageServers(Page<ItArchiveServerVO> page, String keyword);

    /**
     * 便携设备档案分页。
     *
     * @param page 分页参数
     * @param keyword 资产编号/名称/IMEI/Wi-Fi MAC 关键字
     * @return 分页结果
     */
    IPage<ItArchivePortableVO> pagePortables(Page<ItArchivePortableVO> page, String keyword);
}
