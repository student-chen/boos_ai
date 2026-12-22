export const toNum = (v: any): number => {
  const n = Number(v)
  return Number.isFinite(n) ? n : 0
}

export const yuan = (fen: any): string => (toNum(fen) / 100).toFixed(2)

export const yuanUnit = (fen: any): string => `¥${yuan(fen)}`

export const salaryText = (min: any, max: any): string => {
  const a = toNum(min)
  const b = toNum(max)
  if (!a && !b) return '面议'
  if (a && b) return `${Math.round(a / 1000)}-${Math.round(b / 1000)}K`
  return `${Math.round((a || b) / 1000)}K`
}

export const shortTime = (v: any, len = 16): string => {
  if (!v) return '-'
  const s = String(v)
  return s.length > len ? s.slice(0, len) : s
}

export const parseJson = (v: any, fallback: any = {}): any => {
  if (v === null || v === undefined || v === '') return fallback
  if (typeof v === 'object') return v
  try {
    return JSON.parse(String(v))
  } catch {
    return fallback
  }
}

export function downloadText(filename: string, text: string, mime = 'text/csv;charset=utf-8') {
  const blob = new Blob(['\ufeff' + (text || '')], { type: mime })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  URL.revokeObjectURL(url)
}

export const csvEscape = (v: any): string => {
  const s = v === null || v === undefined ? '' : String(v)
  return /[",\n\r]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s
}
