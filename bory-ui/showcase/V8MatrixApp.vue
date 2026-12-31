<script setup lang="ts">
/**
 * V8 矩阵夹具（R-h Rev.7）
 *
 * 硬约束：
 *  · 每个 variant 恰好 1 个按钮 —— 驱动用 `.bz-button--<variant>` 定位，count 必须为 1；
 *  · 不写任何尺寸/内距样式 —— 量到的 height / padding / font-size 必须来自令牌与密度档，
 *    夹具自己一旦写死尺寸，断言就变成自证；
 *  · 不引入 Element Plus、不读全局状态。
 */
import { BzButton } from '../src/components/Bz/BzButton/index.ts'

const VARIANTS = ['primary', 'secondary', 'text', 'danger'] as const
</script>

<template>
  <main id="v8-matrix-root">
    <h1>V8 矩阵夹具 · Rev.7（4 variant × 3 density = 12 点）</h1>
    <p>密度由 <code>?density=compact|standard|comfortable</code> 注入；每个 variant 恰好 1 个按钮。</p>
    <div>
      <div v-for="variant in VARIANTS" :key="variant" :data-v8-cell="variant">
        <BzButton :variant="variant">{{ variant }}</BzButton>
      </div>
    </div>
  </main>
</template>
