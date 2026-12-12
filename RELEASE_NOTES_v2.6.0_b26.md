# Dominó Grand Prix — v2.6.0 (versionCode 26)

Fecha: 12 de diciembre de 2026

## Notas de la versión (para Google Play)

```
<es-ES>
• Privacidad: Política y Opciones de privacidad desde Ajustes.
• La app respeta el idioma del teléfono al instalarse (es, en, fr, it, pt, de).
• Música y efectos se silencian por separado.
• Confirmación al salir de una partida con Atrás.
• Pantalla de sede traducida y textos corregidos.
• La compra sin anuncios se refleja al volver a la app.
• Más ligera, con botones más grandes y etiquetas de accesibilidad.
</es-ES>
<en-US>
• Privacy: Policy and Privacy options available from Settings.
• The app now follows your phone's language on install (es, en, fr, it, pt, de).
• Music and sound effects can be muted separately.
• Confirmation when leaving a match with Back.
• Venue screen fully translated and circuit copy fixed.
• Remove-ads purchase shows up when you return to the app.
• Lighter app, bigger buttons and screen-reader labels.
</en-US>
```

Play admite 500 caracteres por idioma: estos textos tienen 412 cada uno.

## Notas técnicas (para el repo)

- Cumplimiento: botón de Opciones de privacidad (UMP) con re-evaluación del consentimiento y descarte del
  intersticial si se retira; enlace a la política de privacidad en Ajustes; reglas de backup que excluyen el
  flag PRO de la copia en la nube (y lo conservan en el traslado entre dispositivos).
- Facturación: se deja de retirar el PRO ante una consulta silenciosa vacía; resincronización al volver a primer
  plano con throttle de 30 s; `launchBillingFlow` en el hilo principal.
- Anuncios: el banner de logros espera a que se cierre el intersticial; cooldown persistido entre arranques.
- i18n: idioma inicial desde `Locale`, textos de la pantalla de sede, burbujas y nombres de IA en 6 idiomas;
  eliminado `localizeVenue` (código muerto con la sede equivocada) y corregido el subtítulo del World Tour.
- Audio: 5 pistas OGG sin uso eliminadas (−1,44 MB), audio focus real, interruptores separados de música y efectos.
- UI: `enableEdgeToEdge`, inset de recorte (notch), botones de cabecera de 48 dp con `contentDescription`.
- Refactor: `ScoreBoard`, `PlayerBadge` y `MesaActionButton` extraídos a `TableChrome.kt` (−205 líneas en la mesa).
- R8: desactivado con motivo documentado (eliminaba `androidx.room.Room` y el arranque fallaba creando
  `WorkDatabase`). El AAB queda en 19,05 MB; con R8 serían ~13 MB, pero no se activa sin prueba en dispositivo.
- Artefacto: `PLAY_STORE_RELEASE/DominoGrandPrix_2.6.0_b26_com.horts.dominoimperial.aab`
  (19,05 MB, SHA-256 D07A77AD9770ABD01C07BF3A0C5DE26B9A6985915B6A88F5540DAE91EC06D897).

## Verificación

- `./gradlew test` → 265 tests, 0 fallos.
- `assembleRelease` + `bundleRelease` sin R8.
- Pendiente: prueba manual en dispositivo (arranque, progreso guardado, compra, cierre del intersticial) y
  `connectedDebugAndroidTest`.
