<template>
  <div class="route-component-missing">
    <div class="route-component-missing__card">
      <div class="route-component-missing__code">404</div>
      <h1 class="route-component-missing__title">页面组件缺失</h1>
      <p class="route-component-missing__desc">该页面对应的前端组件不存在，请联系管理员检查菜单配置或部署内容。</p>
      <div class="route-component-missing__actions">
        <router-link to="/index" class="route-component-missing__btn route-component-missing__btn--primary">
          返回首页
        </router-link>
        <button type="button" class="route-component-missing__btn" @click="handleReload">
          刷新页面
        </button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
function handleReload(): void {
  window.location.reload()
}
</script>

<style scoped>
.route-component-missing {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 60vh;
  padding: 24px;
  box-sizing: border-box;
  color: #1f2937;
}

.route-component-missing__card {
  width: 100%;
  max-width: 480px;
  padding: 32px;
  box-sizing: border-box;
  border-radius: 12px;
  background: #ffffff;
  box-shadow: 0 8px 30px rgba(15, 23, 42, 0.08);
  text-align: center;
}

.route-component-missing__code {
  display: inline-block;
  margin-bottom: 16px;
  padding: 4px 10px;
  border-radius: 999px;
  background: #fff7ed;
  color: #c2410c;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.08em;
}

.route-component-missing__title {
  margin: 0 0 12px;
  font-size: 22px;
  font-weight: 600;
  line-height: 1.4;
}

.route-component-missing__desc {
  margin: 0 0 20px;
  font-size: 14px;
  line-height: 1.7;
  color: #6b7280;
}

.route-component-missing__actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
}

.route-component-missing__btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 96px;
  height: 36px;
  padding: 0 16px;
  box-sizing: border-box;
  border: 1px solid #d1d5db;
  border-radius: 6px;
  background: #ffffff;
  color: #374151;
  font-size: 14px;
  text-decoration: none;
  cursor: pointer;
}

.route-component-missing__btn:hover {
  border-color: #93c5fd;
  color: #1d4ed8;
}

.route-component-missing__btn--primary {
  border-color: #1d4ed8;
  background: #1d4ed8;
  color: #ffffff;
}

.route-component-missing__btn--primary:hover {
  border-color: #1e40af;
  background: #1e40af;
  color: #ffffff;
}
</style>
