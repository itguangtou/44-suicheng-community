import type { Fee } from '../api/modules/fees'
import { yuan } from '../store/communityStore'

export function feeGroups(rows: Fee[], houseId: string, paid: boolean, checked: string[], now = new Date()) {
  const month = now.getFullYear() + '-' + String(now.getMonth() + 1).padStart(2, '0')
  const selected = new Set(checked)
  const cycles = new Map<string, Fee[]>()
  const pending: string[] = []
  let current = 0, previous = 0, future = 0, total = 0
  const ids: string[] = []
  for (const row of rows) {
    if (!houseId || row.houseId !== houseId) continue
    const settled = row.status === 'paid'
    if (!settled) {
      pending.push(row.id)
      if (row.cycleText === month) current += row.amount
      else if (row.cycleText < month) previous += row.amount
      else future += row.amount
      if (!paid && selected.has(row.id)) {
        ids.push(row.id)
        total += row.amount
      }
    }
    if (settled !== paid) continue
    const lines = cycles.get(row.cycleText) || []
    lines.push(row)
    cycles.set(row.cycleText, lines)
  }
  const months = Array.from(cycles, ([cycle, lines]) => ({
    cycle, label: cycle === month ? '本月' : cycle < month ? '往期' : '后续账期',
    amount: yuan(lines.reduce((sum, line) => sum + line.amount, 0)),
    on: !paid && lines.every(line => selected.has(line.id)),
    lines: lines.map(line => ({
      id: line.id, item: line.item, leadingBracket: line.item?.startsWith('【') || false,
      basis: line.basis || '', urged: !paid && line.urged,
      amount: yuan(line.amount), on: !paid && selected.has(line.id),
    })),
  })).sort((a,b) => Number(b.cycle === month) - Number(a.cycle === month) || b.cycle.localeCompare(a.cycle))
  return {
    months, checked: ids, checkedTotal: yuan(total), unpaidCount: pending.length,
    allChecked: pending.length > 0 && pending.length === ids.length,
    unpaidTotal: yuan(current + previous + future), currentTotal: yuan(current),
    previousTotal: yuan(previous), futureTotal: future ? yuan(future) : '',
  }
}
