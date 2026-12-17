package com.bory.gad.dorm.daily.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.daily.dto.DormStatisticsSnapshotGenerateRequest;
import com.bory.gad.dorm.daily.dto.DormStatisticsSnapshotQuery;
import com.bory.gad.dorm.daily.vo.DormStatisticsSnapshotVO;

import java.time.LocalDate;
import java.util.List;

/** 宿舍统计快照服务。 */
public interface IDormStatisticsSnapshotService {

    IPage<DormStatisticsSnapshotVO> page(DormStatisticsSnapshotQuery query);

    DormStatisticsSnapshotVO detail(Long companyId, Long id);

    /** 按日期（及可选楼栋）查询快照，不存在时返回 null。 */
    DormStatisticsSnapshotVO byDate(Long companyId, LocalDate snapshotDate, Long buildingId);

    /** 生成或刷新单条快照（buildingId 为空表示公司汇总快照）。 */
    DormStatisticsSnapshotVO generate(DormStatisticsSnapshotGenerateRequest request);

    /** 生成或刷新指定日期下公司汇总 + 所有楼栋快照。 */
    List<DormStatisticsSnapshotVO> generateAll(DormStatisticsSnapshotGenerateRequest request);
}
