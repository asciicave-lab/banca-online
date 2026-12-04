import { LitElement, css, html } from 'lit'
import { customElement, state } from 'lit/decorators.js'
import { api, sesionGuardada } from '../api'
import type { Sesion } from '../api'
import { estilosBase } from '../estilos'

/**
 * Componente raíz: guarda la sesión y decide qué pantalla se ve según la ruta (#/...).
 * Los hijos avisan con eventos (p. ej. "navegar") y la app reacciona: comunicación de abajo arriba.
 */
@customElement('banca-app')
export class BancaApp extends LitElement {
  @state() private sesion: Sesion | null = sesionGuardada()
  @state() private ruta = location.hash || '#/posicion'
  @state() private aviso = ''

  connectedCallback() {
    super.connectedCallback()
    window.addEventListener('hashchange', this.alCambiarRuta)
    window.addEventListener('sesion-caducada', this.alCaducar)
  }

  disconnectedCallback() {
    window.removeEventListener('hashchange', this.alCambiarRuta)
    window.removeEventListener('sesion-caducada', this.alCaducar)
    super.disconnectedCallback()
  }

  private alCambiarRuta = () => { this.ruta = location.hash || '#/posicion' }
  private alCaducar = () => {
    this.sesion = null
    this.aviso = 'Tu sesión ha caducado por seguridad. Vuelve a entrar.'
  }

  private navegar(e: CustomEvent<string>) { location.hash = e.detail }

  private alEntrar(e: CustomEvent<Sesion>) {
    this.sesion = e.detail
    this.aviso = ''
    location.hash = e.detail.cliente.rol === 'GESTOR' ? '#/gestor' : '#/posicion'
  }

  private salir() {
    api.logout()
    this.sesion = null
    location.hash = ''
  }

  private pantalla() {
    const [, seccion, parametro] = this.ruta.split('/')
    const gestor = this.sesion?.cliente.rol === 'GESTOR'
    switch (seccion) {
      case 'cuenta': return html`<banca-movimientos .iban=${decodeURIComponent(parametro ?? '')}></banca-movimientos>`
      case 'transferir': return html`<banca-transferencia .ibanOrigen=${parametro ?? ''}></banca-transferencia>`
      case 'historial': return html`<banca-historial></banca-historial>`
      case 'gestor': return gestor ? html`<banca-gestor></banca-gestor>` : html`<p>No tienes acceso a esta sección.</p>`
      default: return gestor ? html`<banca-gestor></banca-gestor>` : html`<banca-posicion-global></banca-posicion-global>`
    }
  }

  render() {
    if (!this.sesion) {
      return html`<banca-login .aviso=${this.aviso} @sesion-iniciada=${this.alEntrar}></banca-login>`
    }
    const seccion = this.ruta.split('/')[1]
    const gestor = this.sesion.cliente.rol === 'GESTOR'
    return html`
      <header>
        <div class="contenido">
          <a class="logo" href="#/">Banca<b>Lab</b></a>
          <nav>
            ${gestor
              ? html`<a href="#/gestor" class=${seccion === 'gestor' ? 'activo' : ''}>Clientes</a>`
              : html`
                  <a href="#/posicion" class=${!seccion || seccion === 'posicion' || seccion === 'cuenta' ? 'activo' : ''}>Posición global</a>
                  <a href="#/transferir" class=${seccion === 'transferir' ? 'activo' : ''}>Transferir</a>
                  <a href="#/historial" class=${seccion === 'historial' ? 'activo' : ''}>Mis transferencias</a>`}
          </nav>
          <div class="usuario">
            <span>${this.sesion.cliente.nombre}</span>
            <button class="secundario" @click=${this.salir}>Salir</button>
          </div>
        </div>
      </header>
      <main @navegar=${this.navegar}>${this.pantalla()}</main>
      <footer>Proyecto de práctica · ningún dato es real · BancaLab no es un banco</footer>
    `
  }

  static styles = [estilosBase, css`
    header { background: var(--azul-oscuro); color: #fff; }
    .contenido { max-width: 1040px; margin: 0 auto; padding: 0 20px; height: 64px; display: flex; align-items: center; gap: 32px; }
    .logo { color: #fff; text-decoration: none; font-size: 1.35rem; letter-spacing: -0.02em; }
    .logo b { color: var(--azul-claro); }
    nav { display: flex; gap: 4px; flex: 1; }
    nav a { color: #c9d6e6; text-decoration: none; padding: 8px 14px; border-radius: 4px; font-weight: 600; font-size: 0.95rem; }
    nav a:hover { color: #fff; background: rgba(255, 255, 255, 0.08); }
    nav a.activo { color: #fff; box-shadow: inset 0 -3px 0 var(--azul-claro); border-radius: 0; }
    .usuario { display: flex; align-items: center; gap: 12px; font-size: 0.9rem; }
    .usuario button { color: #fff; border-color: rgba(255, 255, 255, 0.5); padding: 6px 14px; }
    .usuario button:hover { background: rgba(255, 255, 255, 0.1); }
    main { max-width: 1040px; margin: 28px auto; padding: 0 20px; }
    footer { text-align: center; color: var(--texto-suave); font-size: 0.8rem; padding: 24px; }
    @media (max-width: 760px) {
      .contenido { gap: 12px; height: auto; flex-wrap: wrap; padding: 12px 20px; }
      nav { order: 3; flex-basis: 100%; overflow-x: auto; }
      .usuario span { display: none; }
    }
  `]
}
