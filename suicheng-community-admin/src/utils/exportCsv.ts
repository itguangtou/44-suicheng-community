// Preserve text identifiers and prevent formula evaluation in spreadsheets.
export function exportCsv(name: string, rows: unknown[][]) {
  const cells = rows.map(row => row.map(raw => {
    let value = String(raw ?? '')
    if (typeof raw === 'string' && (/^\s*[=+@-]/.test(value) || /^\d{15,}$/.test(value))) value = "'" + value
    return '"' + value.replace(/"/g, '""') + '"'
  }).join(',')).join('\r\n')
  const link = document.createElement('a')
  link.href = URL.createObjectURL(new Blob(['\ufeff', cells], {type:'text/csv;charset=utf-8'}))
  link.download = name + '.csv'
  link.click()
  setTimeout(() => URL.revokeObjectURL(link.href), 1000)
}
