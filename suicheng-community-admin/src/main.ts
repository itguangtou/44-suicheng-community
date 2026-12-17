import 'virtual:svg-icons-register'
import 'element-plus/dist/index.css'
import '@/styles/tailwind.css'
import '@/styles/element-overwrite.scss'
import '@/styles/transition.scss'

import { createApp } from 'vue'
import App from './App.vue'
import { setupDirectives } from './directives'
import { setupPlugins } from './plugins'
import router from './router'
import pinia from './store'

const app = createApp(App)

app.use(pinia)
app.use(router)
setupPlugins(app)
setupDirectives(app)

app.mount('#app')
