import { css } from 'lit'

/** Estilos comunes que comparten los componentes (cada uno tiene su Shadow DOM aislado). */
export const estilosBase = css`
  :host { display: block; font-family: var(--fuente); color: var(--texto); }
  h1, h2, h3 { color: var(--azul-oscuro); margin: 0; }
  .tarjeta { background: var(--superficie); border-radius: var(--radio); box-shadow: var(--sombra); padding: 20px; }
  button {
    font: inherit; font-weight: 600; cursor: pointer; border-radius: 4px; padding: 10px 18px;
    border: 1px solid var(--azul-medio); background: var(--azul-medio); color: #fff;
  }
  button:hover { background: var(--azul); }
  button.secundario { background: transparent; color: var(--azul-medio); }
  button.secundario:hover { background: #eef4fa; }
  button.peligro { border-color: var(--rojo); background: transparent; color: var(--rojo); }
  button:disabled { opacity: 0.5; cursor: not-allowed; }
  button.enlace { border: none; background: none; color: var(--azul-medio); padding: 0; font-weight: 600; }
  label { display: flex; flex-direction: column; gap: 6px; font-size: 0.85rem; color: var(--texto-suave); font-weight: 600; }
  input, select {
    font: inherit; font-size: 1rem; padding: 10px 12px; border: 1px solid var(--borde); border-radius: 4px;
    color: var(--texto); background: #fff;
  }
  input:focus, select:focus { outline: 2px solid var(--azul-claro); border-color: var(--azul-medio); }
  .error { background: #fdecea; color: var(--rojo); border-radius: 4px; padding: 10px 14px; font-size: 0.9rem; }
  .error small { display: block; color: var(--texto-suave); margin-top: 4px; }
  .ok { background: #e6f4f4; color: var(--verde); border-radius: 4px; padding: 10px 14px; }
  .positivo { color: var(--verde); }
  .negativo { color: var(--texto); }
  .suave { color: var(--texto-suave); font-size: 0.85rem; }
  .estado { font-size: 0.7rem; font-weight: 700; padding: 2px 8px; border-radius: 99px; letter-spacing: 0.03em; }
  .estado.ACTIVA { background: #e6f4f4; color: var(--verde); }
  .estado.BLOQUEADA { background: #fdecea; color: var(--rojo); }
  .mono { font-family: ui-monospace, "Cascadia Mono", Consolas, monospace; letter-spacing: 0.02em; }
`
