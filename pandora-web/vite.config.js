import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { resolve } from 'path'
import { readFileSync } from 'node:fs'
import { Agent } from 'node:https'

const contractLanguageModel = 'contract-ocr/chi_sim.traineddata.gz'
const languageModelPath = resolve(__dirname, 'node_modules/@tesseract.js-data/chi_sim/4.0.0_best_int/chi_sim.traineddata.gz')

function contractOcrAssets() {
  return {
    name: 'contract-ocr-assets',
    configureServer(server) {
      server.middlewares.use(`/${contractLanguageModel}`, (_request, response) => {
        response.setHeader('Content-Type', 'application/octet-stream')
        response.end(readFileSync(languageModelPath))
      })
    },
    generateBundle() {
      this.emitFile({ type: 'asset', fileName: contractLanguageModel, source: readFileSync(languageModelPath) })
    }
  }
}

function apiProxy() {
  if (process.env.VITE_API_TARGET === 'local') {
    return { target: 'http://localhost:8080', changeOrigin: true }
  }

  // 仅云端 API 代理信任与 Android 共用的自签证书，保留目标 IP 校验。
  const ca = readFileSync(resolve(__dirname, '../app/src/main/res/raw/server_cert.pem'))
  return {
    target: 'https://123.56.153.138:8080',
    changeOrigin: true,
    secure: true,
    agent: new Agent({ ca })
  }
}

export default defineConfig(({ command }) => ({
  plugins: [vue(), contractOcrAssets()],
  resolve: {
    alias: {
      '@': resolve(__dirname, 'src')
    }
  },
  server: {
    port: 3000,
    open: true,
    proxy: command === 'serve' ? { '/api': apiProxy() } : undefined
  }
}))
