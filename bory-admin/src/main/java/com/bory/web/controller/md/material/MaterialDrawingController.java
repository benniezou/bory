package com.bory.web.controller.md.material;

import java.io.File;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.file.FileUtils;
import com.bory.material.domain.MaterialDrawing;
import com.bory.material.service.IMaterialDrawingService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 物料图纸档案Controller
 * <p>
 * 挂在物料档案下使用，提供：
 * - 按物料查询图纸列表（GET /material/drawing/list?materialId=）
 * - 上传图纸（POST /material/drawing/upload，multipart：file + 元数据）
 * - 修改元数据（PUT /material/drawing，文件/物料/图纸编号不可改）
 * - 设为当前版本（PUT /material/drawing/{id}/current）
 * - 作废版本（PUT /material/drawing/{id}/obsolete）
 * - 删除（DELETE /material/drawing/{ids}，逻辑删除）
 * - 下载（GET /material/drawing/{id}/download，带权限校验）
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@RestController
@RequestMapping("/material/drawing")
public class MaterialDrawingController extends BaseController
{
    @Autowired
    private IMaterialDrawingService drawingService;

    /**
     * 查询某物料的图纸列表
     */
    @PreAuthorize("@ss.hasPermi('material:drawing:list')")
    @GetMapping("/list")
    public TableDataInfo list(MaterialDrawing drawing)
    {
        return getDataTable(drawingService.selectDrawingPage(startPage(), drawing));
    }

    /**
     * 获取图纸详情
     */
    @PreAuthorize("@ss.hasPermi('material:drawing:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(drawingService.selectDrawingById(id));
    }

    /**
     * 上传图纸：文件与元数据一次提交，避免两步上传产生孤儿文件
     */
    @PreAuthorize("@ss.hasPermi('material:drawing:add')")
    @Log(title = "物料图纸", businessType = BusinessType.INSERT)
    @PostMapping("/upload")
    public AjaxResult upload(@Valid @ModelAttribute MaterialDrawing drawing,
                             @RequestParam("file") MultipartFile file)
    {
        return success(drawingService.uploadDrawing(drawing, file));
    }

    /**
     * 修改图纸元数据（图纸名称/类型/版本/生效日期/备注）
     */
    @PreAuthorize("@ss.hasPermi('material:drawing:edit')")
    @Log(title = "物料图纸", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody MaterialDrawing drawing)
    {
        return toAjax(drawingService.updateDrawing(drawing));
    }

    /**
     * 设为当前生效版本（同物料同图纸号的其它版本自动取消当前标记）
     */
    @PreAuthorize("@ss.hasPermi('material:drawing:edit')")
    @Log(title = "物料图纸", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/current")
    public AjaxResult setCurrent(@PathVariable Long id)
    {
        return toAjax(drawingService.setCurrent(id));
    }

    /**
     * 作废版本
     */
    @PreAuthorize("@ss.hasPermi('material:drawing:edit')")
    @Log(title = "物料图纸", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/obsolete")
    public AjaxResult obsolete(@PathVariable Long id)
    {
        return toAjax(drawingService.obsolete(id));
    }

    /**
     * 删除图纸（逻辑删除，物理文件保留）
     */
    @PreAuthorize("@ss.hasPermi('material:drawing:remove')")
    @Log(title = "物料图纸", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(drawingService.deleteDrawingByIds(ids));
    }

    /**
     * 下载图纸文件（原始文件名）
     */
    @PreAuthorize("@ss.hasPermi('material:drawing:query')")
    @GetMapping("/{id}/download")
    public void download(@PathVariable Long id, HttpServletResponse response) throws Exception
    {
        MaterialDrawing drawing = drawingService.selectDrawingById(id);
        File file = drawingService.loadDrawingFile(id);
        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        FileUtils.setAttachmentResponseHeader(response, drawing.getFileName());
        FileUtils.writeBytes(file.getAbsolutePath(), response.getOutputStream());
    }
}
