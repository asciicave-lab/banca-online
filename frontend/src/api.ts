// Cliente HTTP de la API bancaria. Todas las llamadas pasan por el API Gateway.

export interface Cliente { id: number; nombre: string; email: string; rol: 'CLIENTE' | 'GESTOR' }
export interface Sesion { accessToken: string; expira: string; cliente: Cliente }
export interface Cuenta {
  iban: string; ibanFormateado: string; alias: string; saldo: number
  moneda: string; estado: 'ACTIVA' | 'BLOQUEADA' | 'CANCELADA'; limiteDiario: number
}
export interface PosicionGlobal { saldoTotal: number; moneda: string; cuentas: Cuenta[] }
export interface Movimiento {
  id: number; tipo: 'INGRESO' | 'TRANSFERENCIA_EMITIDA' | 'TRANSFERENCIA_RECIBIDA'
  importe: number; saldoResultante: number; concepto: string; referenciaTransferencia: string | null; fecha: string
}
export interface Transferencia {
  referencia: string; ibanOrigen: string; ibanDestino: string; beneficiario: string
  importe: number; concepto: string; fecha: string; estado: string
}
export interface Pagina<T> { elementos: T[]; pagina: number; tamano: number; total: number; totalPaginas: number }
export interface ClienteConCuentas { cliente: Cliente; cuentas: Cuenta[] }

/** Error de la API con el "codigo" estable que envía el servidor (Problem Details, RFC 9457). */
export class ErrorApi extends Error {
  codigo: string
  estado: number
  idPeticion: string | null
  constructor(mensaje: string, codigo: string, estado: number, idPeticion: string | null) {
    super(mensaje)
    this.codigo = codigo
    this.estado = estado
    this.idPeticion = idPeticion
  }
}

const CLAVE_SESION = 'bancalab.sesion'

// La sesión se guarda en sessionStorage: se borra al cerrar la pestaña (más seguro que localStorage)
export function sesionGuardada(): Sesion | null {
  const texto = sessionStorage.getItem(CLAVE_SESION)
  if (!texto) return null
  const sesion = JSON.parse(texto) as Sesion
  return new Date(sesion.expira) > new Date() ? sesion : null
}

function guardarSesion(sesion: Sesion | null) {
  if (sesion) sessionStorage.setItem(CLAVE_SESION, JSON.stringify(sesion))
  else sessionStorage.removeItem(CLAVE_SESION)
}

async function peticion<T>(ruta: string, opciones: RequestInit = {}): Promise<T> {
  const cabeceras = new Headers(opciones.headers)
  const sesion = sesionGuardada()
  if (sesion) cabeceras.set('Authorization', `Bearer ${sesion.accessToken}`)
  if (opciones.body) cabeceras.set('Content-Type', 'application/json')

  const respuesta = await fetch(`/api/v1${ruta}`, { ...opciones, headers: cabeceras })
  const idPeticion = respuesta.headers.get('X-Request-Id')

  if (respuesta.status === 401 && ruta !== '/auth/login') {
    guardarSesion(null)
    window.dispatchEvent(new CustomEvent('sesion-caducada'))
    throw new ErrorApi('Tu sesión ha caducado. Vuelve a entrar.', 'SESION_CADUCADA', 401, idPeticion)
  }
  if (!respuesta.ok) {
    let problema: { detail?: string; codigo?: string; campos?: Record<string, string> } = {}
    try { problema = await respuesta.json() } catch { /* respuesta sin cuerpo */ }
    const campos = problema.campos ? ': ' + Object.entries(problema.campos).map(([c, m]) => `${c} ${m}`).join(', ') : ''
    throw new ErrorApi((problema.detail ?? `Error ${respuesta.status}`) + campos,
      problema.codigo ?? 'ERROR', respuesta.status, idPeticion)
  }
  return respuesta.status === 204 ? (undefined as T) : (await respuesta.json() as T)
}

export const api = {
  async login(email: string, password: string): Promise<Sesion> {
    const sesion = await peticion<Sesion>('/auth/login', { method: 'POST', body: JSON.stringify({ email, password }) })
    guardarSesion(sesion)
    return sesion
  },
  logout() { guardarSesion(null) },

  posicionGlobal: () => peticion<PosicionGlobal>('/posicion-global'),
  cuenta: (iban: string) => peticion<Cuenta>(`/cuentas/${iban}`),

  movimientos(iban: string, filtros: { pagina?: number; tipo?: string; desde?: string; hasta?: string }) {
    const p = new URLSearchParams({ pagina: String(filtros.pagina ?? 0), tamano: '10' })
    if (filtros.tipo) p.set('tipo', filtros.tipo)
    if (filtros.desde) p.set('desde', filtros.desde)
    if (filtros.hasta) p.set('hasta', filtros.hasta)
    return peticion<Pagina<Movimiento>>(`/cuentas/${iban}/movimientos?${p}`)
  },

  /** La clave de idempotencia la genera el formulario una sola vez: si se reintenta, no se cobra dos veces. */
  transferir(clave: string, datos: { ibanOrigen: string; ibanDestino: string; importe: number; concepto: string }) {
    return peticion<Transferencia>('/transferencias', {
      method: 'POST', body: JSON.stringify(datos), headers: { 'Idempotency-Key': clave },
    })
  },
  historial: (pagina = 0) => peticion<Pagina<Transferencia>>(`/transferencias?pagina=${pagina}&tamano=10`),

  gestor: {
    clientes: () => peticion<ClienteConCuentas[]>('/gestor/clientes'),
    ingreso: (iban: string, importe: number, concepto: string) =>
      peticion<Cuenta>(`/gestor/cuentas/${iban}/ingresos`, { method: 'POST', body: JSON.stringify({ importe, concepto }) }),
    bloqueo: (iban: string, bloqueada: boolean) =>
      peticion<Cuenta>(`/gestor/cuentas/${iban}/bloqueo`, { method: 'PUT', body: JSON.stringify({ bloqueada }) }),
  },
}
