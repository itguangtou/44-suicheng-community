import { envConfig, demoBaseUrl } from '../config/env'

export const API_CONFIG = {
  baseUrl: envConfig.baseUrl,
  demoBaseUrl,
  timeout: 15000,
  tokenHeader: 'Authorization',
  tokenPrefix: 'Bearer ',
}
