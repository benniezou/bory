package com.bory.fms.asset.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.asset.domain.vo.ItArchiveComputerVO;
import com.bory.fms.asset.domain.vo.ItArchivePortableVO;
import com.bory.fms.asset.domain.vo.ItArchiveServerVO;
import com.bory.fms.asset.domain.vo.ItImportCandidateVO;
import org.apache.ibatis.annotations.Param;

/**
 * IT 档案引入候选与分类列表查询 Mapper。
 * <p>
 * 候选口径：资产分类与目标档案一致（COMPUTER 台式机/SERVER/PORTABLE 便携式计算机）、未报废、
 * 尚未引入扩展档案；列表口径：扩展行（del_flag=0）关联主档（del_flag=0），
 * 扩展未完善记录一并返回由前端标记。
 * </p>
 *
 * @author bory
 * @date 2026-12-07
 */
public interface AssetItArchiveMapper
{
    /**
     * 可引入候选资产。
     *
     * @param itType 档案类型（COMPUTER/SERVER/PORTABLE）
     * @param keyword 已转义的关键字（资产编号/名称模糊）
     * @return 候选列表
     */
    List<ItImportCandidateVO> selectImportCandidates(@Param("itType") String itType,
            @Param("keyword") String keyword);

    /**
     * 电脑档案分页。
     *
     * @param page 分页参数
     * @param keyword 已转义的关键字（资产编号/名称/主机名/IP）
     * @return 分页结果
     */
    IPage<ItArchiveComputerVO> selectComputerArchivePage(Page<ItArchiveComputerVO> page,
            @Param("keyword") String keyword);

    /**
     * 服务器档案分页。
     *
     * @param page 分页参数
     * @param keyword 已转义的关键字（资产编号/名称/主机名/业务IP/机柜号）
     * @return 分页结果
     */
    IPage<ItArchiveServerVO> selectServerArchivePage(Page<ItArchiveServerVO> page,
            @Param("keyword") String keyword);

    /**
     * 便携设备档案分页。
     *
     * @param page 分页参数
     * @param keyword 已转义的关键字（资产编号/名称/IMEI/Wi-Fi MAC）
     * @return 分页结果
     */
    IPage<ItArchivePortableVO> selectPortableArchivePage(Page<ItArchivePortableVO> page,
            @Param("keyword") String keyword);
}
