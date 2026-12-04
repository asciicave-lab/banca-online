import { LitElement, css, html } from 'lit'
import { customElement, property, state } from 'lit/decorators.js'
import { ErrorApi, api } from '../api'
import { estilosBase } from '../estilos'

@customElement('banca-login')
export class BancaLogin extends LitElement {
  @property() aviso = ''
  @state() private error = ''
  @state() private enviando = false

  private async entrar(e: SubmitEvent) {
    e.preventDefault()
    const datos = new FormData(e.target as HTMLFormElement)
    this.enviando = true
    this.error = ''
    try {
      const sesion = await api.login(String(datos.get('email')), String(datos.get('password')))
      this.dispatchEvent(new CustomEvent('sesion-iniciada', { detail: sesion, bubbles: true, composed: true }))
    } catch (err) {
      this.error = err instanceof ErrorApi ? err.message : 'No se ha podido conectar con el banco'
    } finally {
      this.enviando = false
    }
  }

  private rellenar(email: string) {
    const raiz = this.renderRoot
    ;(raiz.querySelector('[name=email]') as HTMLInputElement).value = email
    ;(raiz.querySelector('[name=password]') as HTMLInputElement).value = 'demo1234'
  }

  render() {
    return html`
      <div class="pantalla">
        <div class="marca">
          <div class="logo">Banca<b>Lab</b></div>
          <p>Tu banca online de práctica: posición global, extractos y transferencias seguras.</p>
        </div>
        <form class="tarjeta" @submit=${this.entrar}>
          <h1>Acceso clientes</h1>
          ${this.aviso ? html`<div class="error">${this.aviso}</div>` : ''}
          <label>Email<input name="email" type="email" autocomplete="username" required></label>
          <label>Contraseña<input name="password" type="password" autocomplete="current-password" required></label>
          ${this.error ? html`<div class="error" role="alert">${this.error}</div>` : ''}
          <button ?disabled=${this.enviando}>${this.enviando ? 'Entrando…' : 'Entrar'}</button>
          <div class="demo">
            <span class="suave">Usuarios de prueba (contraseña demo1234):</span>
            <button type="button" class="enlace" @click=${() => this.rellenar('ana@bancalab.dev')}>Ana (cliente)</button>
            <button type="button" class="enlace" @click=${() => this.rellenar('luis@bancalab.dev')}>Luis (cliente)</button>
            <button type="button" class="enlace" @click=${() => this.rellenar('gestor@bancalab.dev')}>Gestora</button>
          </div>
        </form>
      </div>
    `
  }

  static styles = [estilosBase, css`
    .pantalla { min-height: 100vh; display: grid; grid-template-columns: 1fr 1fr; }
    .marca { background: linear-gradient(160deg, var(--azul-oscuro), var(--azul)); color: #fff; padding: 64px; display: flex; flex-direction: column; justify-content: center; }
    .logo { font-size: 2.6rem; letter-spacing: -0.03em; }
    .logo b { color: var(--azul-claro); }
    .marca p { font-size: 1.15rem; color: #c9d6e6; max-width: 380px; line-height: 1.5; }
    form { align-self: center; justify-self: center; width: min(400px, 90%); display: flex; flex-direction: column; gap: 16px; padding: 32px; }
    .demo { display: flex; flex-wrap: wrap; gap: 6px 14px; padding-top: 8px; border-top: 1px solid var(--borde); }
    .demo .suave { flex-basis: 100%; }
    @media (max-width: 760px) {
      .pantalla { grid-template-columns: 1fr; }
      .marca { padding: 32px; }
    }
  `]
}
