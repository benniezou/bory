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
// 契约验证台：三层弹层、表单内回车/Tab、局部密度容器
const layer1 = ref(false)
const layer2 = ref(false)
const layer3 = ref(false)
const localDensityOpen = ref(false)
const submitCount = ref(0)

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

function onDemoSubmit(): void {
  submitCount.value += 1
}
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
        <p class="sc__body">
          这是一个真实可交互的对话框：打开时焦点进入面板（优先正文，不落到「关闭」按钮），
          关闭后回到触发按钮；打开期间背景滚动被锁定（引用计数，关掉所有弹层才解锁）。
        </p>
        <!-- 显式首焦：写在包装容器上也生效，会向下解析到内部 input -->
        <div data-bz-autofocus>
          <BzInput v-model="inputText" placeholder="在弹窗里继续输入（data-bz-autofocus 包装）" clearable />
        </div>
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

    <section class="sc__panel">
      <h2 class="sc__h2">5. 契约验证台（每次重构后跑一遍）</h2>

      <div class="sc__row">
        <BzButton @click="layer1 = true">连续打开 3 层 Dialog</BzButton>
        <BzButton type="secondary" @click="localDensityOpen = true">在 compact 容器内打开弹层</BzButton>
      </div>
      <p class="sc__hint">
        三层：每层 z-index 递增；一次 ESC 只关栈顶；关闭后焦点回到上一层内的触发按钮。
        compact 容器：弹层 Teleport 到 body 后会继承触发点所在容器的 data-bz-density（局部密度覆盖）。
      </p>

      <div class="sc__local" data-bz-density="compact">
        <span class="sc__hint">这个容器自带 data-bz-density="compact"（全局密度不同也不受影响）</span>
        <div class="sc__row">
          <BzButton type="secondary" @click="localDensityOpen = true">容器内打开弹层</BzButton>
          <BzInput v-model="inputText" placeholder="容器内输入（紧凑高度）" clearable />
        </div>
      </div>

      <form class="sc__form" @submit.prevent="onDemoSubmit">
        <BzInput v-model="inputText" placeholder="表单内输入，回车不应提交" clearable />
        <BzButton>默认 type=button（点击不提交）</BzButton>
        <BzButton type="text" @click="submitCount = 0">清零计数</BzButton>
        <span class="sc__hint">submit 事件次数：{{ submitCount }}</span>
      </form>
      <p class="sc__hint">
        滚动锁定：打开任意弹层后滚轮不再滚动背景（body overflow=hidden + data-bz-scroll-locked），
        多层只加计数，关掉最后一层才还原；有真实滚动条时会补 paddingRight，避免页面横向抖动。
      </p>
      <p class="sc__hint">
        判读口径（实测得出，勿混淆两个契约）：点击 BzButton 永不提交（原生 button，无 submit 语义）；
        但在「表单内只有一个字段、且没有 submit 按钮」时，浏览器会做隐式提交（HTML 规范行为），
        回车依然会触发 submit。表单场景的 Enter 语义属于业务决定，BZ 不代为决定。
      </p>
      <p class="sc__hint">
        Tab 顺序：控制条 → 三个按钮 → 输入框 → 弹层内控件；弹层打开后焦点只在栈顶弹层内循环。
      </p>

      <!-- 三层栈 -->
      <BzDialog v-model="layer1" title="第一层" :width="520">
        <p class="sc__body">栈深 0。</p>
        <template #footer>
          <BzButton type="secondary" @click="layer2 = true">打开第二层</BzButton>
          <BzButton type="primary" @click="layer1 = false">关闭第一层</BzButton>
        </template>
      </BzDialog>
      <BzDialog v-model="layer2" title="第二层" :width="460">
        <p class="sc__body">栈深 1：按 ESC 只会关掉这一层。</p>
        <template #footer>
          <BzButton type="secondary" @click="layer3 = true">打开第三层</BzButton>
          <BzButton type="primary" @click="layer2 = false">关闭第二层</BzButton>
        </template>
      </BzDialog>
      <BzDialog v-model="layer3" title="第三层" :width="400">
        <p class="sc__body">栈深 2：栈顶。关闭后焦点回到第二层的「打开第三层」按钮。</p>
        <template #footer>
          <BzButton type="primary" @click="layer3 = false">关闭第三层</BzButton>
        </template>
      </BzDialog>

      <!-- 局部密度容器内的弹层 -->
      <BzDialog v-model="localDensityOpen" title="继承 compact 的弹层" :width="480">
        <p class="sc__body">
          本弹层挂在 body 上，但根节点被写入了 data-bz-density="compact"，因此控件走 28px 档。
        </p>
        <BzInput v-model="inputText" placeholder="紧凑输入" clearable />
        <template #footer>
          <BzButton type="primary" @click="localDensityOpen = false">关闭</BzButton>
        </template>
      </BzDialog>
    </section>

    <section class="sc__panel">
      <h2 class="sc__h2">6. 状态语义隔离对照（业务状态 vs 交互状态）</h2>
      <p class="sc__hint">
        两条轴刻意不共用令牌：<b>业务状态</b>（草稿 / 待审核 / 已过账 / 已冲销）只从
        <code>--bz-biz-status-*</code> 取值；<b>交互状态</b>（disabled / loading / invalid / readonly）
        只从 <code>--bz-comp-*</code> 与 <code>--bz-color-*</code> 取值。把「待审核」画成黄色控件、
        或把「禁用」当成一种业务状态，都是把两条轴混成一条。
      </p>
      <div class="sc__row">
        <span class="sc__state sc__state--draft">草稿</span>
        <span class="sc__state sc__state--pending">待审核</span>
        <span class="sc__state sc__state--posted">已过账</span>
        <span class="sc__state sc__state--reversed">已冲销</span>
      </div>
      <div class="sc__row">
        <BzButton disabled>disabled（交互态）</BzButton>
        <BzButton loading>loading（交互态）</BzButton>
        <BzInput :model-value="inputText" :invalid="true" placeholder="invalid（交互态）" />
        <BzInput :model-value="inputText" readonly placeholder="readonly（交互态）" />
      </div>
    </section>

    <footer class="sc__footer">
      <span>BZ 组件零 Element Plus 依赖：本页未引入其组件、指令与样式（详见隔离扫描门禁）。</span>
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

/* 契约验证台：局部密度容器 + 表单 */
.sc__local {
  display: flex;
  flex-direction: column;
  gap: var(--bz-layout-gap);
  padding: var(--bz-comp-panel-padding);
  border: var(--bz-border-width) dashed var(--bz-color-border-strong);
  border-radius: var(--bz-comp-panel-radius);
}

.sc__form {
  display: flex;
  align-items: center;
  gap: var(--bz-space-inline-sm);
  margin-top: var(--bz-space-stack-sm);
}

.sc__state {
  display: inline-flex;
  align-items: center;
  height: var(--bz-control-height);
  padding: 0 var(--bz-space-gap-base);
  border: var(--bz-border-width) solid currentColor;
  border-radius: var(--bz-radius-pill);
  font-size: var(--bz-font-size-sm);
  font-variant-numeric: tabular-nums;
}

.sc__state--draft {
  color: var(--bz-biz-status-draft);
}

.sc__state--pending {
  color: var(--bz-biz-status-pending);
}

.sc__state--posted {
  color: var(--bz-biz-status-posted);
}

.sc__state--reversed {
  color: var(--bz-biz-status-reversed);
}
</style>
