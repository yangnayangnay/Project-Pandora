const TOKEN_KEY = 'pandora_token'
const USER_KEY = 'pandora_user'
const webRoles = new Set(['ADMIN', 'FOUNDER', 'DEPT_HEAD', 'TEAM_LEADER', 'EMPLOYEE'])

export function isWebRole(role) {
  return webRoles.has(role)
}

export function getToken() {
  return sessionStorage.getItem(TOKEN_KEY)
}

export function setToken(token) {
  sessionStorage.setItem(TOKEN_KEY, token)
}

export function removeToken() {
  sessionStorage.removeItem(TOKEN_KEY)
}

export function isTokenValid() {
  const token = getToken()
  if (!token) return false
  try {
    const payload = JSON.parse(atob(token.split('.')[1]))
    return isWebRole(payload.role) && payload.exp * 1000 > Date.now()
  } catch (e) {
    return false
  }
}

export function getUser() {
  const user = sessionStorage.getItem(USER_KEY)
  return user ? JSON.parse(user) : null
}

export function setUser(user) {
  sessionStorage.setItem(USER_KEY, JSON.stringify(user))
}

export function removeUser() {
  sessionStorage.removeItem(USER_KEY)
}
