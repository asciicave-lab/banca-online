import { LitElement, css, html } from 'lit'
import { customElement, property } from 'lit/decorators.js'
import type { Cuenta } from '../api'
import { estilosBase } from '../estilos'
import { formatoEuros } from '../formato'

/** Tarjeta reutilizable con el resumen de una cuenta. No pide datos: los recibe por propiedad. */
@customElement('banca-tarjeta-cuenta')
export class BancaTarjetaCuenta extends LitElement {
  @property({ attribute: false }) cuenta!: Cuenta

  private ir(ruta: string) {
    this.dispatchEvent(new CustomEvent('navegar', { detail: ruta, bubbles: true, composed: true }))
  }

  render() {
    const c = this.cuenta
    return html`
      <article class="tarjeta">
        <div class="cabecera">
          <h3>${c.alias}</h3>
          <span class="estado ${c.estado}">${c.estado}</span>
        </div>
        <div class="mono suave">${c.ibanFormateado}</div>
        <div class="saldo">${formatoEuros(c.saldo)}</div>
        <div class="suave">Saldo disponible</div>
        <div class="acciones">
          <button class="secundario" @click=${() => this.ir(`#/cuenta/${c.iban}`)}>Ver movimientos</button>
          <button ?disabled=${c.estado !== 'ACTIVA'} @click=${() => this.ir(`#/transferir/${c.iban}`)}>Transferir</button>
        </div>
      </article>
    `
  }

  static styles = [estilosBase, css`
    article { display: flex; flex-direction: column; gap: 4px; height: 100%; border-top: 4px solid var(--azul-claro); }
    .cabecera { display: flex; justify-content: space-between; align-items: center; }
    .saldo { font-size: 1.9rem; font-weight: 300; color: var(--azul-oscuro); margin-top: 14px; }
    .acciones { display: flex; gap: 8px; margin-top: auto; padding-top: 18px; }
    .acciones button { flex: 1; padding: 8px 10px; }
  `]
}
