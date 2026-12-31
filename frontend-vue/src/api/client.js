let authExpiredHandler = null

export function setAuthErrorHandler(fn) {
  authExpiredHandler = fn
}

function normalizeBody(body) {
  const result = {}
  if (!body || typeof body !== 'object') return result
  for (const [key, value] of Object.entries(body)) {
    if (value !== undefined && value !== null) {
      result[key] = String(value)
    }
  }
  return result
}

async function parseErrorMessage(response) {
  if (response.status === 502 || response.status === 503 || response.status === 504) {
    return '无法连接后端服务，请确认已启动 Java 服务端 (127.0.0.1:8787)'
  }
  try {
    const data = await response.json()
    if (typeof data === 'string' && data.trim()) return data
    if (data && typeof data.message === 'string') return data.message
  } catch {
    // Fallback to HTTP status text
  }
  return `请求失败 (${response.status})`
}

async function request(action, body = {}, token = '') {
  let response
  try {
    response = await fetch(`/api/${action}`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Session': token || '',
      },
      body: JSON.stringify(normalizeBody(body)),
    })
  } catch {
    throw new Error('无法连接后端服务，请确认已启动 Java 服务端 (127.0.0.1:8787)')
  }

  if (!response.ok) {
    const message = await parseErrorMessage(response)
    if (message === '请重新登录' && typeof authExpiredHandler === 'function') {
      authExpiredHandler(message)
    }
    throw new Error(message)
  }

  return response
}

export async function apiPost(action, body = {}, token = '') {
  const response = await request(action, body, token)
  return response.json()
}

export async function apiDownload(action, body = {}, filename, token = '') {
  const response = await request(action, body, token)
  const blob = await response.blob()
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  document.body.appendChild(anchor)
  anchor.click()
  anchor.remove()
  setTimeout(() => URL.revokeObjectURL(url), 5000)
  return filename
}
