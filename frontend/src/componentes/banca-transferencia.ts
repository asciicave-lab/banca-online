import { LitElement, css, html } from 'lit'
import { customElement, property, state } from 'lit/decorators.js'
import { ErrorApi, api } from '../api'
import type { Cuenta, Transferencia } from '../api'
import { estilosBase } from '../estilos'
import { agruparIban, formatoEuros, formatoFecha, ibanValido } from '../formato'

type Paso = 'datos' | 'confirmar' | 'hecha'

/**
 * Transferencia en tres pasos, como en cualquier banca online: datos → confirmación → justificante.
 * La clave de idempotencia se crea al abrir el formulario: si la red falla y se vuelve a pulsar
 * "Confirmar", el banco reconoce la misma operación y no cobra dos veces.
 */
@customElement('banca-transferencia')
export class BancaTransferencia extends LitElement {
  @property() ibanOrigen = ''
  @state() private cuentas: Cuenta[] = []
  @state() private paso: Paso = 'datos'
  @state() private datos = { ibanOrigen: '', ibanDestino: '', importe: 0, concepto: '' }
  @state() private ibanTecleado = ''
  @state() private error = ''
  @state() private enviando = false
  @state() private resultado?: Transferencia
  private claveIdempotencia = crypto.randomUUID()

  async connectedCallback() {
    super.connectedCallback()
    try {
      this.cuentas = (await api.posicionGlobal()).cuentas.filter((c) => c.estado === 'ACTIVA')
      this.datos = { ...this.datos, ibanOrigen: this.ibanOrigen || this.cuentas[0]?.iban || '' }
    } catch (e) {
      this.error = (e as Error).message
    }
  }

  private get origen() { return this.cuentas.find((c) => c.iban === this.datos.ibanOrigen) }

  private revisar(e: SubmitEvent) {
    e.preventDefault()
    const form = new FormData(e.target as HTMLFormElement)
    const importe = Number(String(form.get('importe')).replace(',', '.'))
    const destino = this.ibanTecleado.replace(/\s+/g, '')
    this.error = ''
    if (!ibanValido(destino)) { this.error = 'El IBAN de destino no es correcto. Revisa los dígitos.'; return }
    if (destino === this.datos.ibanOrigen) { this.error = 'No puedes transferir a la misma cuenta.'; return }
    if (!(importe > 0) || Math.round(importe * 100) !== importe * 100) { this.error = 'Importe no válido (máximo 2 decimales).'; return }
    if (this.origen && importe > this.origen.saldo) { this.error = 'No tienes saldo suficiente en esa cuenta.'; return }
    this.datos = { ibanOrigen: String(form.get('origen')), ibanDestino: destino, importe, concepto: String(form.get('concepto') ?? '') }
    this.paso = 'confirmar'
  }

  private async confirmar() {
    this.enviando = true
    this.error = ''
    try {
      this.resultado = await api.transferir(this.claveIdempotencia, this.datos)
      this.paso = 'hecha'
    } catch (e) {
      const err = e as ErrorApi
      this.error = err.message
      if (err.idPeticion) this.error += ` (referencia de soporte: ${err.idPeticion.slice(0, 8)})`
    } finally {
      this.enviando = false
    }
  }

  private nueva() {
    this.claveIdempotencia = crypto.randomUUID() // una operación nueva necesita una clave nueva
    this.paso = 'datos'
    this.resultado = undefined
    this.ibanTecleado = ''
    this.datos = { ...this.datos, ibanDestino: '', importe: 0, concepto: '' }
  }

  render() {
    return html`
      <div class="tarjeta">
        <h1>Nueva transferencia</h1>
        <ol class="pasos">
          <li class=${this.paso === 'datos' ? 'activo' : 'hecho'}>Datos</li>
          <li class=${this.paso === 'confirmar' ? 'activo' : this.paso === 'hecha' ? 'hecho' : ''}>Confirmación</li>
          <li class=${this.paso === 'hecha' ? 'activo' : ''}>Justificante</li>
        </ol>
        ${this.error ? html`<div class="error" role="alert">${this.error}</div>` : ''}
        ${this.paso === 'datos' ? this.formulario() : this.paso === 'confirmar' ? this.resumen() : this.justificante()}
      </div>
    `
  }

  private formulario() {
    return html`
      <form @submit=${this.revisar}>
        <label>Cuenta de origen
          <select name="origen" @change=${(e: Event) => { this.datos = { ...this.datos, ibanOrigen: (e.target as HTMLSelectElement).value } }}>
            ${this.cuentas.map((c) => html`
              <option value=${c.iban} ?selected=${c.iban === this.datos.ibanOrigen}>
                ${c.alias} · ${c.ibanFormateado.slice(-9)} · ${formatoEuros(c.saldo)}
              </option>`)}
          </select>
        </label>
        <label>IBAN del beneficiario
          <input class="mono" required placeholder="ES00 0000 0000 0000 0000 0000" maxlength="29"
            .value=${this.ibanTecleado}
            @input=${(e: Event) => { this.ibanTecleado = agruparIban((e.target as HTMLInputElement).value) }}>
          ${this.ibanTecleado.replace(/\s/g, '').length === 24
            ? html`<span class=${ibanValido(this.ibanTecleado) ? 'positivo' : 'error-texto'}>
                ${ibanValido(this.ibanTecleado) ? '✓ IBAN correcto' : '✗ Los dígitos de control no cuadran'}</span>`
            : ''}
        </label>
        <div class="fila">
          <label>Importe (€)<input name="importe" inputmode="decimal" required placeholder="0,00" .value=${this.datos.importe ? String(this.datos.importe) : ''}></label>
          <label>Concepto<input name="concepto" maxlength="140" placeholder="Opcional" .value=${this.datos.concepto}></label>
        </div>
        ${this.origen ? html`<p class="suave">Límite diario de esta cuenta: ${formatoEuros(this.origen.limiteDiario)}</p>` : ''}
        <button>Continuar</button>
      </form>
    `
  }

  private resumen() {
    const d = this.datos
    return html`
      <dl>
        <dt>Desde</dt><dd>${this.origen?.alias} <span class="mono suave">${agruparIban(d.ibanOrigen)}</span></dd>
        <dt>Para</dt><dd class="mono">${agruparIban(d.ibanDestino)}</dd>
        <dt>Importe</dt><dd class="grande">${formatoEuros(d.importe)}</dd>
        <dt>Concepto</dt><dd>${d.concepto || 'Transferencia'}</dd>
        <dt>Comisión</dt><dd>${formatoEuros(0)}</dd>
      </dl>
      <div class="acciones">
        <button class="secundario" @click=${() => { this.paso = 'datos' }} ?disabled=${this.enviando}>Modificar</button>
        <button @click=${this.confirmar} ?disabled=${this.enviando}>${this.enviando ? 'Enviando…' : 'Confirmar transferencia'}</button>
      </div>
    `
  }

  private justificante() {
    const t = this.resultado!
    return html`
      <div class="ok">✓ Transferencia realizada correctamente</div>
      <dl>
        <dt>Beneficiario</dt><dd>${t.beneficiario}</dd>
        <dt>Importe</dt><dd class="grande">${formatoEuros(t.importe)}</dd>
        <dt>Fecha</dt><dd>${formatoFecha(t.fecha)}</dd>
        <dt>Referencia</dt><dd class="mono">${t.referencia}</dd>
      </dl>
      <div class="acciones">
        <button class="secundario" @click=${() => { location.hash = '#/posicion' }}>Ir a posición global</button>
        <button @click=${this.nueva}>Hacer otra</button>
      </div>
    `
  }

  static styles = [estilosBase, css`
    .tarjeta { max-width: 620px; margin: 0 auto; display: flex; flex-direction: column; gap: 18px; padding: 28px; }
    h1 { font-size: 1.4rem; }
    .pasos { display: flex; list-style: none; padding: 0; margin: 0; gap: 4px; counter-reset: paso; }
    .pasos li { flex: 1; font-size: 0.8rem; font-weight: 700; color: var(--texto-suave); border-top: 4px solid var(--borde); padding-top: 6px; }
    .pasos li.activo { color: var(--azul); border-color: var(--azul-medio); }
    .pasos li.hecho { color: var(--verde); border-color: var(--verde); }
    form { display: flex; flex-direction: column; gap: 16px; }
    .fila { display: grid; grid-template-columns: 1fr 2fr; gap: 14px; }
    .error-texto { color: var(--rojo); }
    dl { display: grid; grid-template-columns: 130px 1fr; gap: 12px 16px; margin: 0; }
    dt { color: var(--texto-suave); font-size: 0.9rem; }
    dd { margin: 0; }
    .grande { font-size: 1.5rem; color: var(--azul-oscuro); }
    .acciones { display: flex; justify-content: flex-end; gap: 10px; }
  `]
}
