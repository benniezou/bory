package com.bory.gad.canteen.base.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.canteen.base.domain.Canteen;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CanteenMapper extends BaseMapper<Canteen> {
}
