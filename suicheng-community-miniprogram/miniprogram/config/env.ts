export type EnvType = 'DEV' | 'TEST' | 'PROD'

interface EnvConfig {
  baseUrl: string
  env: EnvType
}

const ENV_MAP: Record<EnvType, EnvConfig> = {
  DEV: {
    env: 'DEV',
    baseUrl: 'http://localhost:8080/api',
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

const CURRENT_ENV: EnvType = 'DEV'

export const envConfig: EnvConfig = ENV_MAP[CURRENT_ENV]
