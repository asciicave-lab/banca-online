const euros = new Intl.NumberFormat('es-ES', { style: 'currency', currency: 'EUR' })
const fechaHora = new Intl.DateTimeFormat('es-ES', { dateStyle: 'medium', timeStyle: 'short', timeZone: 'Europe/Madrid' })
const fechaCorta = new Intl.DateTimeFormat('es-ES', { day: '2-digit', month: 'short', timeZone: 'Europe/Madrid' })

export const formatoEuros = (importe: number) => euros.format(importe)
export const formatoFecha = (iso: string) => fechaHora.format(new Date(iso))
export const formatoDia = (iso: string) => fechaCorta.format(new Date(iso))

/** Muestra "ES91 2100 0418 4502 0005 1332" mientras se escribe. */
export const agruparIban = (texto: string) =>
  texto.replace(/\s+/g, '').toUpperCase().replace(/(.{4})(?!$)/g, '$1 ')

/** Comprobación del IBAN en el navegador (la definitiva la hace el servidor). */
export function ibanValido(texto: string): boolean {
  const iban = texto.replace(/\s+/g, '').toUpperCase()
  if (!/^ES\d{22}$/.test(iban)) return false
  const reordenado = iban.slice(4) + iban.slice(0, 4)
  const numerico = reordenado.replace(/[A-Z]/g, (l) => String(l.charCodeAt(0) - 55))
  let resto = 0
  for (const digito of numerico) resto = (resto * 10 + Number(digito)) % 97
  return resto === 1
}

export const TIPOS_MOVIMIENTO: Record<string, string> = {
  INGRESO: 'Ingreso',
  TRANSFERENCIA_EMITIDA: 'Transferencia enviada',
  TRANSFERENCIA_RECIBIDA: 'Transferencia recibida',
}
