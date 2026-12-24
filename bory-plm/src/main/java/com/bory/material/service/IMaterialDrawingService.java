package com.bory.material.service;

import java.io.File;
import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.material.domain.MaterialDrawing;
import org.springframework.web.multipart.MultipartFile;

/**
 * 物料图纸档案Service
 *
 * @author bory
 * @date 2026-11-29
 */
public interface IMaterialDrawingService
{
    /** 按物料查询图纸列表（可按编号/名称/类型/状态过滤） */
    List<MaterialDrawing> selectDrawingList(MaterialDrawing query);

    /** 按物料分页查询图纸列表，供物料详情页图纸页签使用 */
    IPage<MaterialDrawing> selectDrawingPage(Page<MaterialDrawing> page, MaterialDrawing query);

    /** 查询图纸详情 */
    MaterialDrawing selectDrawingById(Long id);

    /** 上传图纸（落盘 + 入库，同组内当前版本互斥） */
    MaterialDrawing uploadDrawing(MaterialDrawing drawing, MultipartFile file);

    /** 修改图纸元数据（文件、物料、编号不可变更） */
    int updateDrawing(MaterialDrawing drawing);

    /** 设为当前生效版本：同物料同图纸号的其它版本取消当前标记 */
    int setCurrent(Long id);

    /** 作废版本：状态置为已作废并取消当前标记 */
    int obsolete(Long id);

    /** 逻辑删除图纸（物理文件保留，便于审计追溯） */
    int deleteDrawingByIds(Long[] ids);

    /** 取图纸物理文件，供下载接口输出 */
    File loadDrawingFile(Long id);
}
