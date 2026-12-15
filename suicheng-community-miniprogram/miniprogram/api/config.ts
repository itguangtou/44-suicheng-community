import { envConfig } from '../config/env'

export const API_CONFIG = {
  baseUrl: envConfig.baseUrl,
  timeout: 15000,
  tokenHeader: 'Authorization',
  tokenPrefix: 'Bearer ',
}
