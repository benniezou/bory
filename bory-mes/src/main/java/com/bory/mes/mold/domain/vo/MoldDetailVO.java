package com.bory.mes.mold.domain.vo;

import java.util.List;

import com.bory.mes.mold.domain.Mold;
import com.bory.mes.mold.domain.MoldComponent;
import com.bory.mes.mold.domain.MoldFile;
import com.bory.mes.mold.domain.MoldLifeRecord;
import com.bory.mes.mold.domain.MoldLocationLog;
import com.bory.mes.mold.domain.MoldProduct;
import com.bory.mes.mold.domain.MoldStatusLog;

/**
 * 模具档案详情（design §7.1：主档 + 适用产品 + 组件 + 附件 + 寿命台账 + 状态历史 + 位置历史）
 * <p>
 * 002 做三个日志 tab 的骨架，004 追加适用产品/组件/附件三个列表。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldDetailVO
{
    /** 模具主档 */
    private Mold mold;

    /** 寿命台账（最近 20 条，倒序） */
    private List<MoldLifeRecord> lifeRecords;

    /** 状态历史（最近 20 条，倒序） */
    private List<MoldStatusLog> statusLogs;

    /** 位置历史（最近 20 条，倒序） */
    private List<MoldLocationLog> locationLogs;

    /** 适用产品（默认项在前） */
    private List<MoldProduct> products;

    /** 组件清单（按组件编号排序） */
    private List<MoldComponent> components;

    /** 附件清单（按上传时间倒序） */
    private List<MoldFile> files;

    public Mold getMold() { return mold; }
    public void setMold(Mold mold) { this.mold = mold; }

    public List<MoldLifeRecord> getLifeRecords() { return lifeRecords; }
    public void setLifeRecords(List<MoldLifeRecord> lifeRecords) { this.lifeRecords = lifeRecords; }

    public List<MoldStatusLog> getStatusLogs() { return statusLogs; }
    public void setStatusLogs(List<MoldStatusLog> statusLogs) { this.statusLogs = statusLogs; }

    public List<MoldLocationLog> getLocationLogs() { return locationLogs; }
    public void setLocationLogs(List<MoldLocationLog> locationLogs) { this.locationLogs = locationLogs; }

    public List<MoldProduct> getProducts() { return products; }
    public void setProducts(List<MoldProduct> products) { this.products = products; }

    public List<MoldComponent> getComponents() { return components; }
    public void setComponents(List<MoldComponent> components) { this.components = components; }

    public List<MoldFile> getFiles() { return files; }
    public void setFiles(List<MoldFile> files) { this.files = files; }
}
