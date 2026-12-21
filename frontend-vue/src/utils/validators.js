import { getBeijingNow } from './time'

export function isValidPatientId(value) {
  return /^\d{10}$/.test(String(value || '').trim())
}

export function isValidDoctorId(value) {
  return /^\d{8}$/.test(String(value || '').trim())
}

export function isValidPhone(value) {
  return /^1[3-9]\d{9}$/.test(String(value || '').trim())
}

export function isValidPassword(value) {
  return typeof value === 'string' && value.trim().length >= 4 && value.length <= 128
}

export function parseIdCard(card) {
  const value = String(card || '').trim()
  if (!value) {
    return { valid: false, birthDate: '', age: null, adultOk: false, message: '' }
  }
  if (!/^\d{18}$/.test(value)) {
    return {
      valid: false,
      birthDate: '',
      age: null,
      adultOk: false,
      message: `需为 18 位数字（当前 ${value.length} 位）`,
    }
  }
  const year = Number(value.slice(6, 10))
  const month = Number(value.slice(10, 12))
  const day = Number(value.slice(12, 14))
  const checkDate = new Date(Date.UTC(year, month - 1, day))
  const calendarValid =
    year >= 1900 &&
    month >= 1 &&
    month <= 12 &&
    day >= 1 &&
    day <= 31 &&
    checkDate.getUTCFullYear() === year &&
    checkDate.getUTCMonth() === month - 1 &&
    checkDate.getUTCDate() === day

  if (!calendarValid) {
    return {
      valid: false,
      birthDate: '',
      age: null,
      adultOk: false,
      message: '身份 ID 中的出生日期无效',
    }
  }

  const now = getBeijingNow()
  let age = now.year - year
  if (now.monthNum < month || (now.monthNum === month && now.day < day)) {
    age -= 1
  }
  const birthDate = `${year}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`
  const adultOk = age >= 10
  return {
    valid: true,
    birthDate,
    age,
    adultOk,
    message: adultOk ? `出生日期 ${birthDate} · ${age} 周岁` : `当前 ${age} 周岁，注册须年满 10 周岁`,
  }
}

export function maskIdCard(card) {
  const s = String(card || '')
  if (s.length !== 18) return s
  return `${s.slice(0, 6)}********${s.slice(14)}`
}

const DEPT_PALETTES = [
  { bg: '#EAF2EE', fg: '#1B4D3E', border: '#C9DDD4' }, // Botanical Pine
  { bg: '#EDF1F6', fg: '#2C4A6B', border: '#CDD8E6' }, // Slate Indigo
  { bg: '#F7EFE6', fg: '#7A4E22', border: '#E8D5BE' }, // Warm Ochre
  { bg: '#F2EEF5', fg: '#533E68', border: '#DDD3E5' }, // Muted Plum
  { bg: '#EBF3F4', fg: '#235962', border: '#CAE0E3' }, // Mineral Teal-Grey
  { bg: '#F5ECEB', fg: '#7B3935', border: '#E4CECC' }, // Terracotta Clay
]

export function getDeptColorStyle(dept) {
  const text = String(dept || '')
  let hash = 0
  for (let i = 0; i < text.length; i++) {
    hash = (hash * 31 + text.charCodeAt(i)) >>> 0
  }
  return DEPT_PALETTES[hash % DEPT_PALETTES.length]
}

export function getStateBadgeClass(state) {
  if (state === '已预约') return 'badge-brand'
  if (state === '已完成') return 'badge-neutral'
  if (state === '已取消') return 'badge-sand'
  return 'badge-sand'
}
