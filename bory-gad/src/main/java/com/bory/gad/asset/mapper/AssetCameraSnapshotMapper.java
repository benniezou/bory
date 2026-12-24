package com.bory.gad.asset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.asset.domain.AssetCameraSnapshot;
import org.apache.ibatis.annotations.Mapper;

/**
 * 摄像头抓拍记录 Mapper
 *
 * @author bory
 * @date 2026-12-05
 */
@Mapper
public interface AssetCameraSnapshotMapper extends BaseMapper<AssetCameraSnapshot>
{
}
