import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import App from './App.vue'
import router from './router'
import './styles/global.css'
import './styles/element-override.css'
import './styles/theme-blue.css'
import './styles/theme-yellow.css'
import './styles/theme-light-latte.css'
import './styles/theme-light-sakura.css'
import './styles/theme-light-mint.css'

const app = createApp(App)
const pinia = createPinia()

app.use(pinia)
app.use(router)
app.use(ElementPlus)

app.mount('#app')
