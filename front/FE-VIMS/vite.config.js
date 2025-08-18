import { fileURLToPath, URL } from 'node:url'
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

export default defineConfig(({ mode }) => {
  // loadEnv로 환경변수 불러오기 (VITE_ 붙은 애들만 자동 로드)
  const env = loadEnv(mode, process.cwd())
  const proxyTarget = env.VITE_API_BASE_URL

  return {
    plugins: [
      vue(),
      vueDevTools(),
    ],
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url))
      },
    },
    server: {
      proxy: {
        '/api': {
          target: proxyTarget, // '/api'가 중복되지 않도록 정규화된 타겟 사용
          changeOrigin: true,
          secure: false,
          // pathRewrite는 기본적으로 불필요. 타겟을 정규화해서 '/api' 접두어 그대로 유지
        },
      },
    },
  }
})
