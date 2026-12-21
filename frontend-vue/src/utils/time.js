const BEIJING_OFFSET_MS = 8 * 3600 * 1000
const WEEKDAYS = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']

function pad(n) {
  return String(n).padStart(2, '0')
}

export function getBeijingNow() {
  const nowMs = Date.now()
  const shifted = new Date(nowMs + BEIJING_OFFSET_MS)
  const year = shifted.getUTCFullYear()
  const month = shifted.getUTCMonth() + 1
  const day = shifted.getUTCDate()
  const hour = shifted.getUTCHours()
  const minute = shifted.getUTCMinutes()
  return {
    year,
    monthNum: month,
    day,
    hour,
    minute,
    ms: nowMs,
    date: `${year}-${pad(month)}-${pad(day)}`,
    month: `${year}-${pad(month)}`,
    time: `${pad(hour)}:${pad(minute)}`,
  }
}

export function getBeijingDateOffset(days) {
  const shifted = new Date(Date.now() + BEIJING_OFFSET_MS + days * 86400 * 1000)
  return `${shifted.getUTCFullYear()}-${pad(shifted.getUTCMonth() + 1)}-${pad(shifted.getUTCDate())}`
}

export function parseBeijingVisitMs(visit) {
  if (!visit || visit.length < 16) return NaN
  const [datePart, timePart] = visit.slice(0, 16).split(' ')
  if (!datePart || !timePart) return NaN
  const [y, m, d] = datePart.split('-').map(Number)
  const [hh, mm] = timePart.split(':').map(Number)
  return Date.UTC(y, m - 1, d, hh, mm) - BEIJING_OFFSET_MS
}

export function formatDateMeta(dateStr) {
  if (!dateStr || dateStr.length < 10) {
    return { shortDate: '', weekday: '', relative: '', fullLabel: '' }
  }
  const [y, m, d] = dateStr.slice(0, 10).split('-').map(Number)
  const weekday = WEEKDAYS[new Date(Date.UTC(y, m - 1, d)).getUTCDay()]
  const today = getBeijingDateOffset(0)
  const tomorrow = getBeijingDateOffset(1)
  const dayAfter = getBeijingDateOffset(2)
  let relative = ''
  if (dateStr === today) relative = '今天'
  else if (dateStr === tomorrow) relative = '明天'
  else if (dateStr === dayAfter) relative = '后天'
  return {
    shortDate: `${m}月${d}日`,
    weekday,
    relative,
    fullLabel: `${y}年${m}月${d}日 ${weekday}`,
  }
}

export function formatTimeRange(visit) {
  if (!visit || visit.length < 16) return ''
  const start = visit.slice(11, 16)
  const [hh, mm] = start.split(':').map(Number)
  const totalMin = (hh * 60 + mm + 30) % (24 * 60)
  const end = `${pad(Math.floor(totalMin / 60))}:${pad(totalMin % 60)}`
  return `${start} – ${end}`
}

export function isCancelable(visit) {
  const visitMs = parseBeijingVisitMs(visit)
  if (Number.isNaN(visitMs)) return false
  return visitMs - 30 * 60 * 1000 >= Date.now()
}

export function isPastBeijingSlot(dateStr, timeStr) {
  const visitMs = parseBeijingVisitMs(`${dateStr} ${timeStr}`)
  if (Number.isNaN(visitMs)) return true
  return visitMs <= Date.now()
}

export function getTimePeriod(visit) {
  if (!visit || visit.length < 13) return 'morning'
  const hour = Number(visit.slice(11, 13))
  return hour < 12 ? 'morning' : 'afternoon'
}

export function getGreeting() {
  const { hour } = getBeijingNow()
  if (hour < 6) return '夜深了'
  if (hour < 9) return '早上好'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
}

export function shiftMonth(monthStr, delta) {
  const [y, m] = (monthStr || getBeijingNow().month).split('-').map(Number)
  const idx = y * 12 + (m - 1) + delta
  const ny = Math.floor(idx / 12)
  const nm = (idx % 12) + 1
  return `${ny}-${pad(nm)}`
}

export function generateHalfHourTimes(startHour = 0, endHour = 23) {
  const list = []
  for (let h = startHour; h <= endHour; h++) {
    list.push(`${pad(h)}:00`)
    list.push(`${pad(h)}:30`)
  }
  return list
}
