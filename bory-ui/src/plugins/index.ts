import { App } from 'vue'
import tab from './tab'
import auth from './auth'
import cache from './cache'
import modal from './modal'
import download from './download'
import { installBzServiceBridge } from './bz-service-bridge'

export default function installPlugins(app: App){
  // 页签操作
  app.config.globalProperties.$tab = tab
  // 认证对象
  app.config.globalProperties.$auth = auth
  // 缓存对象
  app.config.globalProperties.$cache = cache
  // 模态框对象
  app.config.globalProperties.$modal = modal
  // 下载文件
  app.config.globalProperties.$download = download
    // BZ 服务门面 → 默认注册 BZ 原生适配器（回滚：installBzServiceBridge('bridge') 走 $modal）
    installBzServiceBridge()
}
