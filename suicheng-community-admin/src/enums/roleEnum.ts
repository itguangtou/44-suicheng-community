export const RoleEnum = {
  MANAGER: 'manager',
  OPERATOR: 'operator',
  SERVICE: 'service',
  FINANCE: 'finance',
  REPAIR: 'repair',
} as const

export type RoleType = (typeof RoleEnum)[keyof typeof RoleEnum]
