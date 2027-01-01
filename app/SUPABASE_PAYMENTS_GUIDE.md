# Nexus + Supabase: Guía de Integración de Pagos Automáticos

Esta guía detalla cómo automatizar la validación de suscripciones Premium en Nexus utilizando Supabase como backend.

## 1. Arquitectura Sugerida

Nexus (Android) <---> Supabase Edge Functions <---> Stripe / Mercado Pago
                           |
                           v
                    Supabase Database (PostgreSQL)

### Por qué usar Supabase?
- **Auth:** Manejo de usuarios (Login con Google/Email) integrado.
- **Database:** Almacena el estado de suscripción (`is_premium`, `expires_at`).
- **Edge Functions:** Código backend (TypeScript) seguro para procesar webhooks de pagos.

## 2. Configuración en Supabase

### Tabla `profiles`
Crea una tabla para rastrear el estado del usuario. Nota: El `id` debe ser de tipo `text` para ser compatible con la "Cédula/ID" que configuras en Nexus.

```sql
create table profiles (
  id text primary key, -- Aquí irá tu Cédula o ID de Nexus
  email text,
  is_premium boolean default false,
  subscription_id text,
  premium_until timestamptz
);
```

### Edge Function `handle-payment`
Esta función recibiría el Webhook de tu pasarela de pago y actualizaría la base de datos.

## 3. Integración en Android (Nexus)

En Nexus, implementaremos un cliente que consulte el estado del perfil en tiempo real.

### Endpoint de Consulta
`GET https://<PROJECT_ID>.supabase.co/rest/v1/profiles?select=is_premium&id=eq.<USER_ID>`

### Cabeceras requeridas:
- `apikey`: Tu `anon` key.
- `Authorization`: `Bearer <USER_TOKEN>`.

## 4. Flujo de Pago Automático

1. **Checkout:** El usuario pulsa "Pagar" -> Se abre un WebView con un link de pago generado por una Edge Function.
2. **Validación:** Al abrir la App de nuevo, Nexus consulta Supabase.
3. **Persistencia:** Si Supabase confirma que es Premium, Nexus guarda esto localmente de forma segura.

---
*Para activar esta integración, deberás configurar `SUPABASE_URL` y `SUPABASE_KEY` en el panel de Secretos.*
