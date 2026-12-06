# API falsa para debug

Permite usar la app sin backend. Solo existe en la versión debug; el APK de release usa siempre la API real.

## Cómo se activa

En `android/local.properties` (no se sube a git):

```properties
cocinavecina.useFakeApi=true
```

Luego sincronizar Gradle. Para volver al backend real, quitar la línea o ponerla en `false`.

También se puede pasar por línea de comandos: `./gradlew assembleDebug -Pcocinavecina.useFakeApi=true`.

## Cuentas de prueba

Contraseña de todas: `una-clave-larga`

| Correo | Rol |
|---|---|
| `comprador@example.com` | Comprador |
| `vendedora@example.com` | Vendedora, con punto de retiro y ofertas |
| `moderador@example.com` | Moderador, con una oferta en revisión |
| `sinverificar@example.com` | Cuenta sin verificar, para probar ese error |

Las cuentas registradas desde la app quedan verificadas al instante.

## Qué funciona

- Todos los endpoints de `CocinaVecinaApi` responden, con 400 ms de pausa para simular la red:
  - ofertas cercanas, ordenadas por distancia y filtradas por radio
  - publicar
  - solicitudes con negociación por turnos, máximo 3 rondas
  - pedidos: código, listo para retiro, entrega y cancelación
  - reportes y moderación
- Los errores llegan con códigos reales (401, 403, 409, 422) y la app muestra los mensajes correspondientes.

## Archivos

- `app/src/debug/java/cl/udec/cocinavecina/data/fake/FakeCocinaVecinaApi.kt`: la API falsa.
- `app/src/debug/java/cl/udec/cocinavecina/data/fake/FakeSeed.kt`: usuarios, ofertas y datos de ejemplo.
- `app/src/debug/java/cl/udec/cocinavecina/data/ApiProvider.kt`: elige la API falsa o la real según `USE_FAKE_API`.
- `app/src/release/java/cl/udec/cocinavecina/data/ApiProvider.kt`: siempre la API real.
- `app/src/main/java/cl/udec/cocinavecina/AppContainer.kt`: usa `ApiProvider.create(...)`.
- `app/build.gradle.kts`: lee `cocinavecina.useFakeApi` y genera `BuildConfig.USE_FAKE_API` en debug.

## Limitaciones

- Los datos viven en memoria: al cerrar la app se pierden las cuentas registradas y lo publicado. Las cuentas de prueba siempre existen. Si quedó guardada la sesión de una cuenta registrada, hay que volver a iniciar sesión.
- Subir fotos no funciona y responde un error. Publicar sin foto.
- Las ofertas están cerca del centro de Concepción (-36.8270, -73.0503). Si se da permiso de ubicación, el emulador suele estar en California y no aparece nada: fijar la ubicación del emulador en Concepción o no activar la ubicación.
- Las reglas de negocio son una aproximación, no las del backend real.
- Para agregar datos de ejemplo, editar `FakeSeed.kt`.

## Para un compañero

1. Traer el código de la API falsa (rama donde esté subida).
2. Agregar `cocinavecina.useFakeApi=true` a su propio `android/local.properties`.
3. Sincronizar Gradle y ejecutar la versión debug.
