/// <reference types="vite/client" />

declare module 'virtual:svg-icons-register' {
  const ids: string[]
  export default ids
}

interface ImportMetaEnv {
  readonly VITE_APP_TITLE: string
  readonly VITE_API_BASE_URL: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
