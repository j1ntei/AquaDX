import https from 'node:https'
import http from 'node:http'
import { defineConfig, loadEnv } from 'vite'
import { svelte } from '@sveltejs/vite-plugin-svelte'
import UnoCSS from '@unocss/svelte-scoped/vite'

// https://vitejs.dev/config/
export default defineConfig(({ command, mode }) => {
  // The data directory may be served by the production site without CORS.
  const host = loadEnv(mode, process.cwd()).VITE_DATA_HOST
  const proxyData = command === 'serve' && /^https?:\/\//.test(host)
  return {
    plugins: [
      UnoCSS(),
      svelte()
    ],
    server: proxyData ? {
      proxy: { '/d/': { target: host, changeOrigin: true, agent: host.startsWith('https:') ? https.globalAgent : http.globalAgent } }
    } : {},
    define: {
      APP_VERSION: JSON.stringify(process.env.npm_package_version),
      ...(proxyData && { 'import.meta.env.VITE_DATA_HOST': JSON.stringify('') }),
    },
  }
})
