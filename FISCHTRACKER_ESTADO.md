# FischTracker — estado del proyecto

Proyecto Android inicial para Samsung Galaxy Note 10 / Android 12.

## Estado técnico actual

- Interfaz inicial y actividad de captura de pantalla con permiso explícito de Android.
- Servicio de captura en primer plano; no realiza toques ni gestos automáticos.
- La lógica de detección/seguimiento del pez todavía no está implementada.
- El workflow de GitHub Actions construye APK debug y AAB release y publica los archivos como artefacto.

## Especificación de pesca basada en la grabación del usuario y guías consultadas

### Etapas que debe reconocer

1. **Lanzamiento:** el jugador mantiene y suelta el control de lanzamiento. En esta fase no se debe confundir la barra de lanzamiento con el minijuego de captura.
2. **SHAKE:** después del lanzamiento aparecen botones circulares con el texto SHAKE en posiciones variables. Cada pulsación mueve el botón a otra posición. El detector debe buscar en toda la pantalla, no en coordenadas fijas. Los toques fuera del botón pueden cancelar la pesca según la configuración del juego.
3. **Picada / inicio del minijuego:** reconocer la transición a la interfaz de recolección.
4. **Seguimiento del pez:** detectar el marcador vertical/indicador del pez, que se desplaza horizontalmente.
5. **Control de la barra:** la zona controlable se mueve a la derecha al mantener pulsada la pantalla y vuelve a la izquierda al soltar. Mantener el marcador dentro de la zona aumenta el progreso; dejarlo fuera lo reduce.
6. **Progreso y resultado:** seguir la barra inferior de progreso hasta detectar captura o pérdida.

### Variaciones que debe soportar

- La zona de control puede cambiar de ancho según la estadística Control de la caña.
- No asumir que el área de control siempre es blanca ni que todos los elementos conservan el mismo color.
- La posición y el movimiento del marcador cambian durante la partida.
- Las posiciones del botón SHAKE son aleatorias.
- La captura de pantalla debe analizarse localmente y solo mientras el usuario autorice MediaProjection.

### Referencias de mecánicas

- Fisch Wiki — Fishing: https://fisch.wiki/wiki/fishing/
- Fisch Wiki — Mechanics: https://fisch.wiki/wiki/mechanics/
- AllThingsHow — How to Fish in Fisch: https://allthings.how/fisch-roblox-how-to-fish-with-cast-shake-and-reel/

## Pendiente antes de llamar a una versión automática

- Implementar y probar detección visual con fotogramas reales del juego y distintas cañas.
- Añadir un servicio de Accesibilidad visible, con permiso concedido manualmente por el usuario, para ejecutar pulsaciones/retenciones cuando la detección sea estable.
- Probar en el Samsung Galaxy Note 10 y validar que no se confundan el botón SHAKE, la barra de lanzamiento y la barra de captura.
- No afirmar que la pesca automática funciona hasta superar esas pruebas.

Para obtener la compilación actual: GitHub → Actions → Build FischTracker → abrir la ejecución más reciente → descargar FischTracker-builds.

La compilación no implica certificación de Google Play Protect ni publicación en Play Store.
