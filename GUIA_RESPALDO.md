# Configurar el respaldo en la nube

La app respalda y restaura todos los eventos y tipos en un archivo `organizador_respaldo.json`, en Dropbox o en Google Drive.

## Dropbox

1. Entra a https://www.dropbox.com/developers/apps y elige **Create app**.
2. Elige **Scoped access** y luego **App folder**, y ponle un nombre.
3. En la pestaña **Permissions**, marca `files.content.write` y `files.content.read`, y presiona **Submit**.
4. En **Settings**, copia el **App key**.
5. Abre `local.properties` (en la raíz del proyecto; no se sube a git) y agrega la línea `DROPBOX_APP_KEY=tu_app_key`. Luego sincroniza Gradle.
6. Mientras la app esté en "Development", solo tu cuenta de Dropbox puede iniciar sesión. Para usar otra cuenta, presiona **Enable additional users** en Settings.

El respaldo queda en `Dropbox/Aplicaciones/<nombre de tu app>/`.

## Google Drive

1. Entra a https://console.cloud.google.com y crea un proyecto.
2. En **APIs y servicios > Biblioteca**, busca **Google Drive API** y presiona **Habilitar**.
3. En **Google Auth Platform** (pantalla de consentimiento de OAuth), llena el nombre de la app y tu correo, y elige el público **Externo**.
4. En **Público > Usuarios de prueba**, agrega las cuentas de Gmail con las que vas a probar.
5. Obtén el SHA-1. En la terminal de Android Studio corre `./gradlew signingReport` y copia el **SHA1** de la variante `debug`.
6. En **Clientes** (Credenciales), crea un **ID de cliente de OAuth** de tipo **Android**, con el paquete `com.example.proyecto` y el SHA-1 del paso 5.

No hace falta copiar ninguna clave al código. Google reconoce la app por el paquete y el SHA-1.

- Cada computadora tiene su propio SHA-1 de debug. Si otro compañero compila la app, crea otro cliente Android con su SHA-1.
- El emulador debe tener Google Play (un ícono de Play Store) y una cuenta de Google iniciada.
- El APK que entregues debe compilarse en una computadora cuyo SHA-1 esté registrado.

El respaldo aparece en tu Drive como `organizador_respaldo.json`.
