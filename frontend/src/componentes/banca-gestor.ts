import { LitElement, css, html } from 'lit'
import { customElement, state } from 'lit/decorators.js'
import { api } from '../api'
import type { ClienteConCuentas, Cuenta } from '../api'
import { estilosBase } from '../estilos'
import { formatoEuros } from '../formato'

/** Panel de oficina: ver clientes, hacer ingresos en efectivo y bloquear cuentas. */
@customElement('banca-gestor')
export class BancaGestor extends LitElement {
  @state() private clientes: ClienteConCuentas[] = []
  @state() private mensaje = ''
  @state() private error = ''

  async connectedCallback() {
    super.connectedCallback()
    await this.cargar()
  }

  private async cargar() {
    try {
      this.clientes = await api.gestor.clientes()
    } catch (e) {
      this.error = (e as Error).message
    }
  }

  private async accion(promesa: Promise<Cuenta>, texto: string) {
    this.error = ''
    this.mensaje = ''
    try {
      await promesa
      this.mensaje = texto
      await this.cargar()
    } catch (e) {
      this.error = (e as Error).message
    }
  }

  private ingreso(c: Cuenta) {
    const texto = prompt(`Importe a ingresar en "${c.alias}" (€):`)
    if (!texto) return
    const importe = Number(texto.replace(',', '.'))
    this.accion(api.gestor.ingreso(c.iban, importe, 'Ingreso en ventanilla'), `Ingreso de ${formatoEuros(importe)} realizado`)
  }

  render() {
    return html`
      <h1>Clientes</h1>
      ${this.mensaje ? html`<div class="ok">${this.mensaje}</div>` : ''}
      ${this.error ? html`<div class="error">${this.error}</div>` : ''}
      ${this.clientes.map(({ cliente, cuentas }) => html`
        <section class="tarjeta">
          <div class="cliente">
            <div><b>${cliente.nombre}</b> <span class="suave">${cliente.email}</span></div>
            <span class="rol">${cliente.rol}</span>
          </div>
          ${cuentas.length === 0 ? html`<p class="suave">Sin cuentas</p>` : html`
            <table>
              ${cuentas.map((c) => html`
                <tr>
                  <td>${c.alias}<div class="mono suave">${c.ibanFormateado}</div></td>
                  <td><span class="estado ${c.estado}">${c.estado}</span></td>
                  <td class="num">${formatoEuros(c.saldo)}</td>
                  <td class="acciones">
                    <button class="secundario" ?disabled=${c.estado !== 'ACTIVA'} @click=${() => this.ingreso(c)}>Ingreso</button>
                    ${c.estado === 'ACTIVA'
                      ? html`<button class="peligro" @click=${() => this.accion(api.gestor.bloqueo(c.iban, true), 'Cuenta bloqueada')}>Bloquear</button>`
                      : html`<button class="secundario" @click=${() => this.accion(api.gestor.bloqueo(c.iban, false), 'Cuenta desbloqueada')}>Desbloquear</button>`}
                  </td>
                </tr>`)}
            </table>`}
        </section>`)}
    `
  }

  static styles = [estilosBase, css`
    h1 { font-size: 1.4rem; margin-bottom: 16px; }
    .ok, .error { margin-bottom: 14px; }
    section { margin-bottom: 16px; }
    .cliente { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
    .rol { font-size: 0.7rem; font-weight: 700; color: var(--azul); background: #eef4fa; padding: 2px 8px; border-radius: 99px; }
    table { width: 100%; border-collapse: collapse; }
    td { padding: 10px 6px; border-top: 1px solid var(--borde); }
    .num { text-align: right; font-weight: 600; white-space: nowrap; }
    .acciones { text-align: right; white-space: nowrap; }
    .acciones button { padding: 6px 12px; margin-left: 6px; }
  `]
}
