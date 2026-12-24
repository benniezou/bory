package com.bory.gad.vehicle.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.domain.Vehicle;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 车辆档案 Mapper。
 *
 * <p>唯一手写 SQL 是里程缓存回写：必须用「读数只增不减」的条件更新，
 * 否则一条补录的历史读数会把当前里程改小。这是 C-834（七处读数无权威）的落点。
 */
@Mapper
public interface VehicleMapper extends BaseMapper<Vehicle> {

    /**
     * 回写里程 / 工时缓存。仅当新读数大于等于现值时才更新，天然幂等且抗乱序补录。
     *
     * @return 受影响行数；0 表示新读数比现值小（乱序或补录），调用方应跳过而非报错
     */
    @Select("UPDATE gad_vehicle "
            + "SET current_mileage_km = #{mileage}, "
            + "    current_work_hours = #{workHours}, "
            + "    last_meter_record_id = #{meterRecordId}, "
            + "    version_no = version_no + 1 "
            + "WHERE id = #{vehicleId} "
            + "  AND del_flag = '0' "
            + "  AND current_mileage_km <= #{mileage} "
            + "  AND current_work_hours <= #{workHours}")
    int refreshMeterCache(@Param("vehicleId") Long vehicleId,
                          @Param("mileage") java.math.BigDecimal mileage,
                          @Param("workHours") java.math.BigDecimal workHours,
                          @Param("meterRecordId") Long meterRecordId);
}
