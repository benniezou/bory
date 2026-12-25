/**
 * EAM 点检域：统一 insp 引擎（模板/计划/任务/记录/整改）的归属地（EAM-00-B B4 自 gad.insp 整体迁入）。
 * <p>
 * 裁定口径：insp_* 为 ADM/EAM 共用的单一写入引擎，按域拆码会产生双份写路径（加剧双写风险），
 * 故引擎整体归 EAM；行政场所/宿舍/车辆巡检、生产巡检在数据与菜单层面分域，
 * 站点/对象通过只读适配（InspObjectPort/InspReferenceMapper）引用 GAD 与 MES 主档，
 * 前端菜单归口见 B6。保养工单簇（eam_maintenance_*）位于 {@link com.bory.eam.maintenance}。
 * </p>
 */
package com.bory.eam.inspection;
