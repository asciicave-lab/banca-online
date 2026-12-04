import { LitElement, css, html } from 'lit'
import { customElement, state } from 'lit/decorators.js'
import { api } from '../api'
import type { PosicionGlobal } from '../api'
import { estilosBase } from '../estilos'
import { formatoEuros } from '../formato'

@customElement('banca-posicion-global')
export class BancaPosicionGlobal extends LitElement {
  @state() private posicion?: PosicionGlobal
  @state() private error = ''

  async connectedCallback() {
    super.connectedCallback()
    try {
      this.posicion = await api.posicionGlobal()
    } catch (e) {
      this.error = (e as Error).message
    }
  }

  render() {
    if (this.error) return html`<div class="error">${this.error}</div>`
    if (!this.posicion) return html`<p class="suave">Cargando tu posición global…</p>`
    const p = this.posicion
    return html`
      <section class="resumen">
        <div>
          <div class="suave">Saldo total en cuentas</div>
          <div class="total">${formatoEuros(p.saldoTotal)}</div>
        </div>
        <div class="suave">${p.cuentas.length} ${p.cuentas.length === 1 ? 'cuenta' : 'cuentas'}</div>
      </section>
      <h2>Cuentas</h2>
      <div class="rejilla">
        ${p.cuentas.map((c) => html`<banca-tarjeta-cuenta .cuenta=${c}></banca-tarjeta-cuenta>`)}
      </div>
    `
  }

  static styles = [estilosBase, css`
    .resumen { background: var(--azul); color: #fff; border-radius: var(--radio); padding: 28px; display: flex; justify-content: space-between; align-items: flex-end; margin-bottom: 28px; }
    .resumen .suave { color: #c9d6e6; }
    .total { font-size: 2.6rem; font-weight: 300; letter-spacing: -0.02em; }
    h2 { font-size: 1.1rem; margin-bottom: 14px; }
    .rejilla { display: grid; grid-template-columns: repeat(auto-fill, minmax(290px, 1fr)); gap: 18px; }
  `]
}
