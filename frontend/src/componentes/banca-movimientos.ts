import { LitElement, css, html } from 'lit'
import { customElement, property, state } from 'lit/decorators.js'
import { api } from '../api'
import type { Cuenta, Movimiento, Pagina } from '../api'
import { estilosBase } from '../estilos'
import { TIPOS_MOVIMIENTO, formatoDia, formatoEuros, formatoFecha } from '../formato'

@customElement('banca-movimientos')
export class BancaMovimientos extends LitElement {
  @property() iban = ''
  @state() private cuenta?: Cuenta
  @state() private pagina?: Pagina<Movimiento>
  @state() private filtros = { pagina: 0, tipo: '', desde: '', hasta: '' }
  @state() private error = ''

  async connectedCallback() {
    super.connectedCallback()
    try {
      this.cuenta = await api.cuenta(this.iban)
      await this.cargar()
    } catch (e) {
      this.error = (e as Error).message
    }
  }

  private async cargar() {
    try {
      this.pagina = await api.movimientos(this.iban, this.filtros)
    } catch (e) {
      this.error = (e as Error).message
    }
  }

  private filtrar(cambio: Partial<typeof this.filtros>) {
    this.filtros = { ...this.filtros, pagina: 0, ...cambio }
    this.cargar()
  }

  render() {
    if (this.error) return html`<div class="error">${this.error}</div>`
    if (!this.cuenta) return html`<p class="suave">Cargando…</p>`
    const c = this.cuenta
    const p = this.pagina
    return html`
      <a href="#/posicion" class="volver">← Posición global</a>
      <section class="tarjeta cabecera">
        <div>
          <h1>${c.alias}</h1>
          <div class="mono suave">${c.ibanFormateado}</div>
        </div>
        <div class="saldo">
          <div class="suave">Saldo</div>
          <div class="importe">${formatoEuros(c.saldo)}</div>
        </div>
      </section>

      <section class="tarjeta">
        <div class="filtros">
          <label>Tipo
            <select @change=${(e: Event) => this.filtrar({ tipo: (e.target as HTMLSelectElement).value })}>
              <option value="">Todos</option>
              ${Object.entries(TIPOS_MOVIMIENTO).map(([v, t]) => html`<option value=${v}>${t}</option>`)}
            </select>
          </label>
          <label>Desde<input type="date" @change=${(e: Event) => this.filtrar({ desde: (e.target as HTMLInputElement).value })}></label>
          <label>Hasta<input type="date" @change=${(e: Event) => this.filtrar({ hasta: (e.target as HTMLInputElement).value })}></label>
        </div>

        ${!p ? html`<p class="suave">Cargando movimientos…</p>`
          : p.elementos.length === 0 ? html`<p class="vacio">No hay movimientos con estos filtros.</p>`
          : html`
            <ul class="lista">
              ${p.elementos.map((m) => html`
                <li title=${formatoFecha(m.fecha)}>
                  <span class="dia">${formatoDia(m.fecha)}</span>
                  <span class="detalle">
                    <b>${m.concepto}</b>
                    <span class="suave">${TIPOS_MOVIMIENTO[m.tipo]}</span>
                  </span>
                  <span class="cifras">
                    <b class=${m.importe > 0 ? 'positivo' : 'negativo'}>${m.importe > 0 ? '+' : ''}${formatoEuros(m.importe)}</b>
                    <span class="suave">${formatoEuros(m.saldoResultante)}</span>
                  </span>
                </li>`)}
            </ul>
            <div class="paginacion">
              <button class="secundario" ?disabled=${p.pagina === 0}
                @click=${() => { this.filtros = { ...this.filtros, pagina: p.pagina - 1 }; this.cargar() }}>Anterior</button>
              <span class="suave">Página ${p.pagina + 1} de ${Math.max(1, p.totalPaginas)} · ${p.total} movimientos</span>
              <button class="secundario" ?disabled=${p.pagina + 1 >= p.totalPaginas}
                @click=${() => { this.filtros = { ...this.filtros, pagina: p.pagina + 1 }; this.cargar() }}>Siguiente</button>
            </div>`}
      </section>
    `
  }

  static styles = [estilosBase, css`
    .volver { color: var(--azul-medio); text-decoration: none; font-weight: 600; display: inline-block; margin-bottom: 14px; }
    section { margin-bottom: 18px; }
    .cabecera { display: flex; justify-content: space-between; align-items: center; }
    h1 { font-size: 1.4rem; }
    .saldo { text-align: right; }
    .importe { font-size: 1.8rem; font-weight: 300; color: var(--azul-oscuro); }
    .filtros { display: flex; gap: 14px; flex-wrap: wrap; padding-bottom: 16px; border-bottom: 1px solid var(--borde); }
    .lista { list-style: none; margin: 0; padding: 0; }
    .lista li { display: grid; grid-template-columns: 70px 1fr auto; gap: 14px; align-items: center; padding: 14px 4px; border-bottom: 1px solid var(--borde); }
    .dia { font-size: 0.8rem; font-weight: 700; color: var(--texto-suave); text-transform: uppercase; }
    .detalle, .cifras { display: flex; flex-direction: column; gap: 2px; }
    .cifras { text-align: right; }
    .vacio { text-align: center; color: var(--texto-suave); padding: 32px 0; }
    .paginacion { display: flex; justify-content: space-between; align-items: center; padding-top: 16px; }
  `]
}
