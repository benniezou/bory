<!--
  BZ Design System · Showcase
  验证目标：Light 主题 · 三档密度 · Button/Input 全状态 · Dialog 真交互 · 未初始化诊断态
-->
<script setup lang="ts">
import { computed, ref } from 'vue'
import { BzButton } from '../src/components/Bz/BzButton/index.ts'
import { BzInput } from '../src/components/Bz/BzInput/index.ts'
import { BzDialog } from '../src/components/Bz/BzDialog/index.ts'
import { BZ_DENSITIES, type BzDensity } from '../src/design-system/types/design-system.ts'
import { applyBzAppearance, clearBzDensity, getBzSnapshot, setBzDensity } from '../src/design-system/runtime/index.ts'

const snapshot = ref(getBzSnapshot())
const inputText = ref('MAT-0001')
const dialogOpen = ref(false)
const nestedOpen = ref(false)
const lastAction = ref('启动态：未初始化')

function refresh(): void {
  snapshot.value = getBzSnapshot()
}

function pickDensity(density: BzDensity): void {
  lastAction.value = `setBzDensity('${density}') → ${setBzDensity(density)}`
  refresh()
}

function initLightStandard(): void {
  const result = applyBzAppearance({ theme: 'light', density: 'standard' })
  lastAction.value = `applyBzAppearance({ theme:'light', density:'standard' }) → ${result}`
  refresh()
}

function resetDensity(): void {
  lastAction.value = `clearBzDensity() → ${clearBzDensity()}（进入诊断态）`
  refresh()
}

const densityLabel = computed(() => snapshot.value.density ?? '未初始化（诊断态）')
const diagnosticsVisible = computed(() => snapshot.value.density === null)
const inputInvalid = computed(() => inputText.value.trim().length === 0)
</script>

<template>
  <main class="sc">
    <header class="sc__header">
      <div>
        <h1 class="sc__title">BZ Design System · Showcase</h1>
        <p class="sc__subtitle">Industrial Professional · Light · Adaptive Density</p>
      </div>
      <div class="sc__snapshot">
        <span class="sc__pill">主题：{{ snapshot.theme ?? '未设置' }}</span>
        <span class="sc__pill">密度：{{ densityLabel }}</span>
      </div>
    </header>

    <section class="sc__panel">
      <h2 class="sc__h2">1. 密度切换（Light 主题）</h2>
      <div class="sc__row">
        <BzButton
          v-for="density in BZ_DENSITIES"
          :key="density"
          :type="snapshot.density === density ? 'primary' : 'secondary'"
          @click="pickDensity(density)"
        >
          {{ density }}
        </BzButton>
        <BzButton type="text" @click="initLightStandard">applyBzAppearance(Light + standard)</BzButton>
        <BzButton type="danger" @click="resetDensity">重置为未初始化</BzButton>
      </div>
      <p class="sc__hint">最近一次调用：{{ lastAction }}</p>
      <p v-if="diagnosticsVisible" class="sc__warn">
        当前密度未初始化：控件高度走 40px 诊断性兜底，并描红虚线边框（CSS 结构性诊断）。打开浏览器控制台可见一次
        console.error 提示。
      </p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">2. BzButton</h2>
      <div class="sc__row">
        <BzButton type="primary" @click="lastAction = 'primary'">primary</BzButton>
        <BzButton type="secondary" @click="lastAction = 'secondary'">secondary</BzButton>
        <BzButton type="text" @click="lastAction = 'text'">text</BzButton>
        <BzButton type="danger" @click="lastAction = 'danger'">danger</BzButton>
      </div>
      <div class="sc__row">
        <BzButton size="small">small</BzButton>
        <BzButton size="default">default</BzButton>
        <BzButton size="large">large</BzButton>
      </div>
      <div class="sc__row">
        <BzButton disabled>disabled</BzButton>
        <BzButton loading>loading</BzButton>
        <BzButton type="secondary" loading>loading(secondary)</BzButton>
        <BzButton type="primary" block>block（占满）</BzButton>
      </div>
      <p class="sc__hint">键盘：Tab 聚焦后 Enter/Space 触发；focus-visible 显示焦点环；loading 时移出 Tab 序列且不可重复触发。</p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">3. BzInput</h2>
      <div class="sc__grid">
        <BzInput v-model="inputText" placeholder="料号" clearable />
        <BzInput :model-value="inputText" placeholder="disabled" disabled />
        <BzInput :model-value="inputText" placeholder="readonly" readonly />
        <BzInput v-model="inputText" :invalid="inputInvalid" placeholder="清空即进入错误态" clearable />
        <BzInput v-model="inputText" size="small" placeholder="small" />
        <BzInput v-model="inputText" size="large" placeholder="large" />
      </div>
      <div class="sc__row">
        <BzInput v-model="inputText" placeholder="带前后缀">
          <template #prefix><span class="sc__affix">料号</span></template>
          <template #suffix><span class="sc__affix">单位</span></template>
        </BzInput>
      </div>
      <p class="sc__hint">当前值：{{ inputText || '（空）' }}</p>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">4. BzDialog（真交互）</h2>
      <div class="sc__row">
        <BzButton @click="dialogOpen = true">打开 Dialog</BzButton>
      </div>
      <p class="sc__hint">
        Teleport 到 body：面板仍处于 html 文档流内，因此 `:root` 上的 BZ 令牌天然继承。ESC / 遮罩 / 关闭按钮 / 焦点恢复均可验证。
      </p>
      <BzDialog v-model="dialogOpen" title="供应商准入确认" :width="560" @close="lastAction = `dialog closed`">
        <p class="sc__body">这是一个真实可交互的对话框：打开时焦点进入面板，关闭后回到触发按钮。</p>
        <BzInput v-model="inputText" placeholder="在弹窗里继续输入" clearable />
        <template #footer>
          <BzButton type="secondary" @click="nestedOpen = true">再开一层</BzButton>
          <BzButton type="secondary" @click="dialogOpen = false">取消</BzButton>
          <BzButton type="primary" @click="dialogOpen = false">确定</BzButton>
        </template>
      </BzDialog>
      <BzDialog v-model="nestedOpen" title="第二层（嵌套）" :width="420">
        <p class="sc__body">
          多层验证：z-index 按栈深度递增；按一次 ESC 只关这一层，下层保持打开；关闭后焦点回到下层内的「再开一层」按钮。
        </p>
        <template #footer>
          <BzButton type="primary" @click="nestedOpen = false">关闭本层</BzButton>
        </template>
      </BzDialog>
    </section>

    <footer class="sc__footer">
      <span>BZ 组件不使用 Element Plus：本页未引入任何 el-* 组件或 .el-* 样式。</span>
      <span>当前外观：{{ snapshot.theme ?? '—' }} / {{ densityLabel }}</span>
    </footer>
  </main>
</template>

<style scoped>
.sc {
  max-width: 960px;
  margin: 0 auto;
  padding: var(--bz-space-page-pad);
  font-family: var(--bz-font-family-sans);
  color: var(--bz-color-text-primary);
}

.sc__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--bz-space-gap-loose);
  padding-bottom: var(--bz-space-stack-base);
}

.sc__title {
  margin: 0;
  font-size: var(--bz-font-size-title);
  font-weight: 600;
}

.sc__subtitle {
  margin: var(--bz-space-inline-xs) 0 0;
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-font-size-sm);
}

.sc__snapshot {
  display: flex;
  gap: var(--bz-space-inline-sm);
}

.sc__pill {
  padding: 2px var(--bz-space-inline-sm);
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  border-radius: var(--bz-radius-pill);
  background: var(--bz-color-surface-card);
  font-size: var(--bz-font-size-sm);
  color: var(--bz-color-text-secondary);
}

.sc__panel {
  margin-bottom: var(--bz-space-stack-base);
  padding: var(--bz-comp-panel-padding);
  background: var(--bz-color-surface-card);
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  border-radius: var(--bz-comp-panel-radius);
}

.sc__h2 {
  margin: 0 0 var(--bz-space-stack-sm);
  font-size: var(--bz-font-size-base);
  font-weight: 600;
}

.sc__row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--bz-comp-control-gap);
}

.sc__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--bz-comp-control-gap);
}

.sc__hint {
  margin: var(--bz-space-stack-sm) 0 0;
  font-size: var(--bz-font-size-sm);
  color: var(--bz-color-text-tertiary);
}

.sc__warn {
  margin: var(--bz-space-stack-sm) 0 0;
  padding: var(--bz-space-inline-sm);
  border-radius: var(--bz-radius-control);
  background: var(--bz-color-tone-bad-bg);
  border: var(--bz-border-width) solid var(--bz-color-tone-bad-border);
  color: var(--bz-color-status-danger);
  font-size: var(--bz-font-size-sm);
}

.sc__affix {
  font-size: var(--bz-font-size-sm);
  color: var(--bz-color-text-tertiary);
}

.sc__body {
  margin: 0 0 var(--bz-space-stack-sm);
  font-size: var(--bz-font-size-base);
  color: var(--bz-color-text-secondary);
}

.sc__footer {
  display: flex;
  justify-content: space-between;
  gap: var(--bz-space-gap-base);
  padding-top: var(--bz-space-stack-base);
  border-top: var(--bz-border-width) solid var(--bz-color-border-default);
  font-size: var(--bz-font-size-xs);
  color: var(--bz-color-text-tertiary);
}

:global(body) {
  margin: 0;
  background: var(--bz-color-surface-page);
}
</style>
