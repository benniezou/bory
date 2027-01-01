/**
 * BzCheckTag 类型契约（EP el-check-tag 替代，Layer 1）
 * ---------------------------------------------------------------------
 * 语义选型（二选一裁决）：`<button type="button" aria-pressed>`，理由——
 * 实测两处「可勾选标签」交互（ESOP 异常来源族筛选 el-check-tag 一处 + 同页
 * el-tag+@click 手写矩阵筛选一处）均为**筛选开关**而非表单字段：
 * button + aria-pressed 表达「按下/弹起」，不参与表单提交，也不会在
 * BzForm 里凭空产生一个 checkbox 值；多选筛选集合由调用方数组自行维护。
 *
 * 受控/非受控：checked 传入即受控（v-model:checked）；不传走内部状态。
 */
export interface BzCheckTagProps {
  /** 受控选中态；undefined = 非受控（组件内部维护） */
  checked?: boolean
  disabled?: boolean
}

/** 事件契约（唯一出口；组件内 defineEmits 必须引用本接口，不再内联副本） */
export interface BzCheckTagEmits {
  (e: 'update:checked', checked: boolean): void
  (e: 'change', checked: boolean): void
}
