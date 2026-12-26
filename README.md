# Spawn Sender

Envía un mensaje repetido N veces en la app de mensajería que elijas (WhatsApp, Mensajes, Telegram, Facebook Messenger, etc.) usando un servicio de accesibilidad.

## Compilar

1. Sube todos los archivos a un repo de GitHub.
2. Ve a la pestaña **Actions** y ejecuta **Build APK** (o haz push a `main`).
3. Descarga el artefacto `spawn-sender-debug` y extrae el APK.

También puedes compilar en local con `gradle assembleDebug` (necesitas JDK 17 y el SDK de Android).

## Usar

1. Instala el APK.
2. Abre la app y pulsa **Activar servicio de accesibilidad**, luego actívalo en Ajustes.
3. Pulsa **Elegir** y selecciona la app destino.
4. Escribe el mensaje, la cantidad y el intervalo.
5. Pulsa **Iniciar**: se abre la app destino, abre el chat de la persona y el envío empieza cuando aparece el campo de texto.
6. El overlay muestra el progreso y permite detener.

## Notas

- El envío se dispara cuando el servicio encuentra un campo de texto editable y un botón de enviar. No envía nada en pantallas sin campo de texto.
- Ajusta el intervalo: WhatsApp tolera bien 1200–2500 ms; con valores muy bajos puede perder mensajes.
- Los textos de los botones se buscan en varios idiomas y también por id (`send`
