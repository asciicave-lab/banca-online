import { LitElement, css, html } from 'lit'
import { customElement, state } from 'lit/decorators.js'
import { api } from '../api'
import type { Pagina, Transferencia } from '../api'
import { estilosBase } from '../estilos'
import { agruparIban, formatoEuros, formatoFecha } from '../formato'

@customElement('banca-historial')
export class BancaHistorial extends LitElement {
  @state() private pagina?: Pagina<Transferencia>
  @state() private error = ''

  async connectedCallback() {
    super.connectedCallback()
    await this.cargar(0)
  }

  private async cargar(n: number) {
    try {
      this.pagina = await api.historial(n)
    } catch (e) {
      this.error = (e as Error).message
    }
  }

  render() {
    if (this.error) return html`<div class="error">${this.error}</div>`
    const p = this.pagina
    return html`
      <div class="tarjeta">
        <h1>Mis transferencias</h1>
        ${!p ? html`<p class="suave">Cargando…</p>`
          : p.elementos.length === 0 ? html`<p class="suave">Todavía no has hecho ninguna transferencia.</p>`
          : html`
            <table>
              <thead><tr><th>Fecha</th><th>Beneficiario</th><th>Concepto</th><th class="num">Importe</th></tr></thead>
              <tbody>
                ${p.elementos.map((t) => html`
                  <tr>
                    <td>${formatoFecha(t.fecha)}</td>
                    <td>${t.beneficiario}<div class="mono suave">${agruparIban(t.ibanDestino)}</div></td>
                    <td>${t.concepto}</td>
                    <td class="num">${formatoEuros(t.importe)}</td>
                  </tr>`)}
              </tbody>
            </table>
            <div class="paginacion">
              <button class="secundario" ?disabled=${p.pagina === 0} @click=${() => this.cargar(p.pagina - 1)}>Anterior</button>
              <span class="suave">Página ${p.pagina + 1} de ${Math.max(1, p.totalPaginas)}</span>
              <button class="secundario" ?disabled=${p.pagina + 1 >= p.totalPaginas} @click=${() => this.cargar(p.pagina + 1)}>Siguiente</button>
            </div>`}
      </div>
    `
  }

  static styles = [estilosBase, css`
    h1 { font-size: 1.4rem; margin-bottom: 16px; }
    table { width: 100%; border-collapse: collapse; }
    th { text-align: left; font-size: 0.75rem; text-transform: uppercase; color: var(--texto-suave); padding: 8px; border-bottom: 2px solid var(--borde); }
    td { padding: 12px 8px; border-bottom: 1px solid var(--borde); vertical-align: top; }
    .num { text-align: right; white-space: nowrap; }
    .paginacion { display: flex; justify-content: space-between; align-items: center; padding-top: 16px; }
  `]
}
