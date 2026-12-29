export type EnvType = 'DEV' | 'TEST' | 'PROD'

interface EnvConfig {
  baseUrl: string
  env: EnvType
}

const ENV_MAP: Record<EnvType, EnvConfig> = {
  DEV: {
    env: 'DEV',
    baseUrl: 'http://127.0.0.1:8080/api',
  },
  TEST: {
    env: 'TEST',
    baseUrl: 'https://test-api.example.com/api',
  },
  PROD: {
    env: 'PROD',
    baseUrl: 'https://it-guangtou.xyz/api',
  },
}

const CURRENT_ENV: EnvType = 'PROD'

export const envConfig: EnvConfig = ENV_MAP[CURRENT_ENV]

// 发布前配置独立演示服务的 HTTPS 域名。未配置时禁止向正式服务提交体验凭据。
export const demoBaseUrl = envConfig.env === 'DEV' ? 'http://127.0.0.1:18136/api' : ''
