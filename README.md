# BancaLab · Banca online de práctica

![CI](https://github.com/asciicave-lab/banca-online/actions/workflows/ci.yml/badge.svg)

Aplicación bancaria full-stack con la misma arquitectura en capas que usan los grandes bancos españoles: un **núcleo transaccional en Java**, una **capa de servicios / API Gateway** y un **frontend de Web Components**.

> Proyecto de aprendizaje. Ningún dato es real y BancaLab no es un banco.

| Capa | Tecnología | Equivalente en la banca (p. ej. BBVA) |
|---|---|---|
| Núcleo bancario | Java 21 · Spring Boot 4 · JPA/Hibernate · Flyway · PostgreSQL | APX (operativa transaccional) |
| API Gateway | Spring Cloud Gateway · Spring Security (JWT) | ASO (exposición de servicios REST) |
| Frontend | Lit · Web Components · TypeScript · Vite | Cells (componentes web) |

```mermaid
flowchart LR
    N[Navegador<br/>Web Components en Lit] -->|HTTPS + JWT| G[API Gateway<br/>:8080]
    G -->|valida token, limita peticiones,<br/>añade X-Request-Id| C[Núcleo bancario<br/>:8081]
    C -->|JPA + Flyway| DB[(PostgreSQL)]
```

## Funciones

- **Clientes:** posición global, extracto de movimientos con filtros y paginación, transferencias en tres pasos (datos → confirmación → justificante) e historial.
- **Gestores:** listado de clientes, ingresos en ventanilla y bloqueo o desbloqueo de cuentas.
- **API REST versionada** (`/api/v1`) y documentada con OpenAPI/Swagger.

## Decisiones técnicas

**Dinero e integridad**
- Los importes son siempre `BigDecimal` con 2 decimales, nunca `double`. Un importe con más decimales se rechaza en vez de redondearse en silencio.
- **Transferencias atómicas:** el cargo, el abono, los dos movimientos y el registro van en una única transacción.
- **Sin carreras ni interbloqueos:** las dos cuentas se bloquean con `SELECT … FOR UPDATE`, siempre en el mismo orden (por id). Hay un test que lanza 20 transferencias a la vez sobre un saldo que solo da para 10: salen exactamente 10.
- **Idempotencia:** cada transferencia lleva una cabecera `Idempotency-Key`. Si la red falla y el cliente reintenta, recibe la transferencia original y no se le cobra dos veces. Una restricción `UNIQUE` en la base de datos lo garantiza incluso si dos reintentos llegan a la vez.
- **IBAN reales:** la validación y la generación usan los dígitos de control ISO 13616 (módulo 97) y los del CCC español. La entidad ficticia es la 9999.
- **Modelo de dominio rico:** las reglas que protegen el saldo están en la propia entidad `Cuenta`. Ningún servicio puede dejarla en negativo ni mover dinero de una cuenta bloqueada.
- **Límite diario** de transferencias por cuenta, contado en hora de Madrid.

**Seguridad**
- **JWT firmado (HS256)**, sin sesión en el servidor. Roles `CLIENTE` y `GESTOR`.
- **Defensa en profundidad:** el gateway valida el token y el núcleo lo vuelve a validar.
- **Las cuentas ajenas responden 404**, no 403, para no revelar que existen.
- **El login tarda lo mismo** exista o no el email: siempre se compara un hash bcrypt, para que el tiempo de respuesta no delate qué emails son clientes.
- **Límite de peticiones** en el gateway (cubo de fichas):
  - 5 intentos de login por minuto y por IP, contra la fuerza bruta;
  - 20 peticiones por segundo y por usuario en el resto de la API.
- **Cabeceras de seguridad:** `X-Frame-Options`, `Content-Security-Policy`, y `Cache-Control: no-store` en los datos bancarios.
- **La sesión del navegador** se guarda en `sessionStorage`, que se borra al cerrar la pestaña.
- **Los contenedores no se ejecutan como root.**

**Calidad**
- **Errores en formato Problem Details (RFC 9457)**, con un `codigo` estable (`SALDO_INSUFICIENTE`, `LIMITE_DIARIO_SUPERADO`…).
- **Trazabilidad:** cada petición lleva un `X-Request-Id` que el gateway propaga al núcleo y devuelve al cliente.
- **Migraciones con Flyway**, y Hibernate en modo `validate`: si el esquema y las entidades no coinciden, la aplicación no arranca.

## Tests

| Proyecto | Qué se prueba |
|---|---|
| `core-bancario` (73) | IBAN y reglas de la cuenta (unitarios); la API completa con MockMvc: seguridad, idempotencia, límites y errores; concurrencia (20 transferencias simultáneas y transferencias cruzadas); PostgreSQL real con **Testcontainers** |
| `api-gateway` (9) | Rutas, JWT, roles, límite de peticiones, `X-Request-Id` y cabeceras, contra un núcleo falso |
| CI | Las tres partes y, además, el sistema completo con Docker Compose y una prueba de humo |

```powershell
cd core-bancario; .\mvnw.cmd test
```

El test con Testcontainers se salta solo si el equipo no tiene Docker. En GitHub Actions sí se ejecuta.

## Ejecutar

### Con Docker (todo en un comando)

```powershell
docker compose up --build
```

Después, abre http://localhost:8080. Levanta PostgreSQL, el núcleo y el gateway con la web. El núcleo no expone ningún puerto: solo se llega a él a través del gateway.

### Sin Docker (Java 21+ y Node.js)

Haz doble clic en `iniciar.bat`, o a mano:

```powershell
cd frontend; npm install; npm run build; cd ..
cd core-bancario; .\mvnw.cmd spring-boot:run      # terminal 1 (H2 en archivo + datos de ejemplo)
cd api-gateway; .\mvnw.cmd spring-boot:run        # terminal 2
```

- Web: http://localhost:8080
- Documentación de la API (Swagger): http://localhost:8080/swagger-ui.html
- Desarrollo del frontend con recarga en caliente: `cd frontend; npm run dev` → http://localhost:5173

**Usuarios de prueba** (contraseña `demo1234`):

| Usuario | Rol |
|---|---|
| `ana@bancalab.dev` | Cliente |
| `luis@bancalab.dev` | Cliente |
| `gestor@bancalab.dev` | Gestor |

## Estructura

```
core-bancario/   Núcleo: dominio (Cuenta, Movimiento, Transferencia), servicios, API REST, seguridad, Flyway
api-gateway/     Rutas, validación JWT, límite de peticiones, X-Request-Id, CORS; sirve la web
frontend/        Web Components en Lit: banca-app, banca-login, banca-posicion-global, banca-tarjeta-cuenta,
                 banca-movimientos, banca-transferencia, banca-historial, banca-gestor
docker-compose.yml, .github/workflows/ci.yml
```
